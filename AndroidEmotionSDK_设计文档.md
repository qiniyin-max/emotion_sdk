# Android AffectSDK 情感识别 SDK 设计文档（v0.3，对齐详细设计）

本文档描述在 Android 端的情感识别 SDK（AffectSDK）的整体架构、接口设计与后端并发批调度方案，覆盖图像、文本、音频、视频的离线与在线识别。后端默认运行在 Linux，模型权重位于`/data/testmllm/models`，服务代码基于本仓库 `AffectGPT`。

## 目标与范围
- 目标：提供一个轻量、易接入的 Android SDK，统一封装多模态情感识别能力，适配弱网与并发场景。
- 范围：
  - 图像情感识别（支持上传前压缩等级）。
  - 文本情感识别。
  - 音频情感识别（离线与在线流式）。
  - 视频情感识别（离线与在线流式，支持分辨率与帧率自适应）。
  - 后端 FastAPI 接口与并发批推理设计（GPU 高效利用）。

## 系统架构
见 `architecture.svg`。总体由 Android SDK、网络层（HTTP/WebSocket）、后端 FastAPI、推理调度器与 GPU 模型服务组成。

![架构图](./architecture.svg)

### 架构要点
- 传输协议：
  - 离线任务：HTTP `multipart/form-data` 或 JSON。
  - 在线任务：WebSocket（双向流式，心跳与重连）。
- 压缩策略：
  - 图像：本地先压缩到指定等级再上传，减少网络与后端预处理开销。
  - 音频：离线采用 AAC/Opus 编码；在线采用分片+VAD（语音活动检测）过滤静音段。
  - 视频：在线动态调整分辨率与帧率，保证实时性（自适应码率/分辨率）。
- 推理后端：统一进入“批调度器”，进行微批（micro-batch）合并，再调用 GPU 模型推理。

## SDK 模块设计（分层与包结构，对齐详细设计 v0.3）
- `core`：`AffectSDK`（入口）、`Config`、`AuthProvider`、`Error`、`MetricsReporter`、`TraceIdProvider`。
- `transport`：`HttpClient`、`WsClient`、`TransportManager`（HTTP/WS 统一封装，重试/心跳/重连）。
- `media`：`MediaPipeline` 抽象与 `ImagePipeline/AudioPipeline/VideoPipeline`（`Resize/JPEG/Opus/VAD/FrameSelect` 步骤）。
- `stream`：`SessionManager`、`StreamSession`、`AudioStreamSession`、`VideoStreamSession`、`RateController`、`BackpressureSignal`。
- `features`：`ImageEmotion`、`TextEmotion`、`AudioEmotion`、`VideoEmotion`（对外 API 层）。
- `contracts`：`EmotionResult`、`StreamEmotionResult`、`WsMessages`（统一数据契约）。
- `utils`：`Json/Bytes/Time` 等通用工具。

### 图像情感识别（Java 示例）
- 压缩等级（建议默认 L1）：
  - `L0`：`224x224`（与模型一致，最省流量）。
  - `L1`：`256x256`（略提高细节）。
  - `L2`：`320x320`（更高细节）。
  - `L3`：`480x480`（高质量，网络良好时可用）。
- 接口（Kotlin 示例）：
```java
public enum ImageCompressLevel { L0_224, L1_256, L2_320, L3_480 }

public final class ImageEmotion {
    public static EmotionResult analyze(AffectSDK sdk, android.graphics.Bitmap bitmap, ImageCompressLevel level) {
        // 设计：ImagePipeline.resize+JPEG -> TransportManager.postMultipart
        return null;
    }
    public static void captureAndAnalyze(androidx.activity.ComponentActivity activity, AffectSDK sdk, ImageCompressLevel level,
                                         java.util.function.Consumer<EmotionResult> callback) {
        // 设计：CameraX拍照->压缩->上传->回调
    }
}
```

### 文本情感识别（Java 示例）
- 直接发送原始文本：
```java
public final class TextEmotion {
    public static EmotionResult analyze(AffectSDK sdk, String text) {
        // 设计：TransportManager.post JSON -> EmotionResult
        return null;
    }
}
```

### 音频情感识别（Java 示例）
- 离线：开始录音->结束录音->文件上传；支持本地临时存储，上传后可选择删除。
- 在线：`AudioStreamSession` 每秒分片上传，VAD 过滤静音（仅上传有效段）。
```java
public final class AudioEmotion {
    public static EmotionResult recordAndAnalyze(AffectSDK sdk, long durationMs, int sampleRate, Encoder encoder) {
        // 设计：录音->（可选Opus）->multipart 上传
        return null;
    }
}

public final class AudioStreamSession extends StreamSession {
    public AudioStreamSession(AffectSDK sdk, int sampleRate) { super(sdk.transports().wsConnect("/ws/v1/emotion/stream")); }
    public void start(java.util.function.Consumer<StreamEmotionResult> onResult) { /* 握手->分片->5s后每秒结果 */ }
    public void stop() { /* 关闭会话 */ }
}
```

### 视频情感识别（Java 示例）
- 离线：用户自行录制或 SDK 打开摄像头录制到文件，再上传。
- 在线：`VideoStreamSession` 使用 CameraX 获取帧+音频；根据网络吞吐自适应调整（帧率、分辨率、JPEG质量）。
```java
public final class VideoEmotion {
    public static EmotionResult analyze(AffectSDK sdk, java.io.File file, android.util.Size maxResolution) { return null; }
}
public final class VideoStreamSession extends StreamSession {
    public VideoStreamSession(AffectSDK sdk, int targetFps, android.util.Size minResolution) { super(sdk.transports().wsConnect("/ws/v1/emotion/stream")); }
    public void start(java.util.function.Consumer<StreamEmotionResult> onResult) { /* 帧抓取->自适应->WS上传 */ }
    public void stop() { /* 关闭会话 */ }
}
```

## 后端接口设计（FastAPI）
- 基础假设：模型权重位于 `/data/testmllm/models`，推理代码复用 `AffectGPT` 模块；采用 GPU 推理。
- 路由：
  - `POST /api/v1/emotion/image`（`multipart/form-data`：`file`，参数：`compress_level`）
  - `POST /api/v1/emotion/text`（JSON：`text`）
  - `POST /api/v1/emotion/audio`（离线，`multipart/form-data`：`file`）
  - `POST /api/v1/emotion/video`（离线，`multipart/form-data`：`file`）
  - `WS  /ws/v1/emotion/stream`（在线：`mode=image|audio|video|multi`，每秒回传一次结果，5s后开始稳定输出）
- 返回统一格式：
```json
{
  "timestamp": 1730000000,
  "mode": "image|text|audio|video|multi",
  "label": "Happiness",
  "scores": {"Happiness":0.82, "Sadness":0.03, ...},
  "reason": "模型的解释性文本（可选）",
  "trace_id": "uuid"
}
```

## 在线流式协议
- 客户端建立 WS 后发送 `init` 消息（模式、期望帧率、最大分辨率、期望延迟）。
- 服务端返回 `ack` 并下发当前限速参数（例如 `max_fps`, `max_resolution`）。
- 之后客户端按约定分片上传：
  - 图像：`{type:"image", payload: base64/jpeg}`
  - 音频：`{type:"audio", payload: pcm/opus}`
  - 视频：`{type:"video", frame: base64/jpeg, audio_chunk: opus}`
- 服务端：从第5秒开始，每秒向会话发送一次最新的情感结果；支持心跳与断线重连。

## 并发与 GPU 批调度设计
见 `scheduler.svg`。核心思想：将来自 HTTP/WS 的多路请求统一进入一个“微批合并（micro-batching）队列”，在满足 `max_batch_size` 与 `max_batch_tokens` 的前提下，触发一次 GPU 推理，随后按 `trace_id` 把结果路由回各个会话。

![调度图](./scheduler.svg)

### 关键参数
- `max_batch_size`：例如 128（与 `evaluation.py` 调整一致）。
- `max_batch_tokens`：防止单批生成超出显存（结合 `SamplingParams.max_tokens`）。
- `batch_timeout_ms`：微批最大等待时间，提升吞吐与延迟权衡。
- `priority`：按会话类型/付费等级分配优先级（在线 > 离线）。

### 伪代码（Python 思路）
```python
class BatchScheduler:
    def __init__(self, engine, max_batch_size=128, max_batch_tokens=4096, timeout_ms=30):
        self.q = PriorityQueue()
        self.engine = engine
        ...

    def submit(self, item):
        self.q.put(item)  # item: {trace_id, inputs, type}

    def run_once(self):
        batch = collect_until(self.q, max_batch_size, max_batch_tokens, timeout_ms)
        outputs = self.engine.generate(batch.inputs)  # vLLM/本地模型
        for out, item in zip(outputs, batch.items):
            route_back(item.trace_id, out)
```

## SDK 与后端数据格式
- 图像：JPEG/PNG（建议 JPEG，质量与分辨率与压缩等级绑定）。
- 音频：PCM16/Opus（在线优先 Opus）；采样率 16k。
- 视频：H.264/MP4（离线）；在线为 JPEG 帧 + Opus 音频分片。
- 文本：UTF-8 JSON。

## 快速使用示例（Java）
```java
AffectSDK sdk = new AffectSDK();
EmotionResult r1 = ImageEmotion.analyze(sdk, bitmap, ImageCompressLevel.L0_224);
EmotionResult r2 = TextEmotion.analyze(sdk, "今天心情很好！");
AudioStreamSession as = new AudioStreamSession(sdk, 16000);
as.start(res -> System.out.println(res.label));
as.stop();
VideoStreamSession vs = new VideoStreamSession(sdk, 15, new android.util.Size(224,224));
vs.start(res -> System.out.println(res.label));
vs.stop();
```

## 弱网自适应策略
- 帧率控制：目标延迟>阈值时降低 `fps`。
- 分辨率控制：带宽<阈值时降低分辨率到 `L0/L1`。
- JPEG 质量：动态降低质量以保证传输实时性。
- 服务器侧回压（backpressure）：通过下发限速参数引导端侧降级。

## 安全与隐私
- 强制 HTTPS；访问令牌或签名校验。
- 端侧最小保留：上传后可立即删除本地临时文件。
- 日志脱敏；仅保留必要统计。

## 运维与监控
- 指标：QPS、批大小、显存占用、端到端延迟、错误率。
- 报警：WS 断连、GPU OOM、接口超时、异常比率升高。

## 实施计划（基础与复杂功能分层推进）
- P0（1–2 周）：图像/文本离线最小闭环 + 后端微批；单测/集成/E2E；组装 AAR 与冒烟测试。
- P1（2–3 周）：音频/视频离线；在线音频流式（握手、VAD、每秒结果）；状态机与指标采集。
- P2（2–3 周）：视频在线流式 + 自适应 + 回压；并发压测与弱网场景；发布流程与回滚预案。

## 参考
- 后端示例参考：`AffectGPT/AffectGPT/evaluation.py` 中 vLLM `SamplingParams` 与批大小设置；批调度与显存安全需结合 `max_tokens` 与 `gpu_memory_utilization`。

---
文档与图示位于 `/data/testmllm/project/AffectGPT/AffectSDK/`，欢迎继续补充接口细节与代码实现。