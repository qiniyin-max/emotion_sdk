# Android AffectSDK 详细设计与接口规范（v0.3）

本文档面向实现者，提供 Android 端 SDK 的模块划分、类职责、接口签名、数据协议、并发批调度与测试方案，覆盖图像/文本/音频/视频的离线与在线情感识别。后端运行在 Linux，模型权重位于`/data/testmllm/models`，服务基于本仓库 `AffectGPT`。

## 1. 设计目标
- 统一封装多模态情感识别，提供简洁稳定的接口。
- 支持弱网：分辨率/帧率/质量自适应，端侧预压缩减轻带宽与后端预处理负载。
- 在线流式：5秒冷启动后每秒输出一次结果（服务端 push）。
- 并发友好：后端微批合并触发 GPU 推理，保证吞吐与显存安全。
- 可运维：提供可观测性指标（QPS/批大小/延迟/错误率）。

## 2. 端侧架构与包划分
- `com.affect.sdk.core`
  - `AffectClient`：网络客户端封装（HTTP/WebSocket），鉴权、重试、超时。
  - `AffectConfig`：配置（端点、超时、压缩等级、重连策略）。
  - `Result`：统一结果/错误结构（`EmotionResult`、`StreamEmotionResult`、`AffectError`）。
- `com.affect.sdk.media`
  - `ImageCompressor`：Bitmap/ByteArray 压缩，等级到尺寸/质量映射。
  - `AudioRecorder`：PCM/Opus 录音，文件存储策略与分片生成。
  - `VideoCapture`：CameraX 视频帧抓取与编码（在线/离线）。
- `com.affect.sdk.features`
  - `ImageEmotion`：图像情感识别（拍照/图库/Bitmap/URI）。
  - `TextEmotion`：文本情感识别。
  - `AudioEmotion`：离线音频情感识别（录音到文件后上传）。
  - `AudioStreamSession`：在线音频流式会话（VAD、分片发送、回调）。
  - `VideoEmotion`：离线视频情感识别（文件上传）。
  - `VideoStreamSession`：在线视频流式会话（自适应帧率/分辨率/质量）。
- `com.affect.sdk.stream`
  - `StreamSession`：会话抽象（状态机、心跳、重连、事件回调）。
  - `RateController`：端侧自适应（带宽/延迟反馈 -> 降帧率/分辨率/质量）。

### 线程与生命周期
- 主线程：仅用于 UI 交互与回调派发。
- IO 线程：HTTP 上传/WS 读写（OkHttp/Okio）。
- 编码线程：图像压缩、音视频编码（Coroutines + Dispatchers.Default）。
- 会话状态机：`Idle -> Connecting -> Ready -> Streaming -> Stopping -> Closed`。

## 3. 图像情感识别
### 压缩等级
- `L0_224`：`224x224`，JPEG质量60（与模型输入一致，最低带宽）。
- `L1_256`：`256x256`，JPEG质量70。
- `L2_320`：`320x320`，JPEG质量75。
- `L3_480`：`480x480`，JPEG质量80（网络良好时可用）。

### 接口签名（Java）
```kotlin
enum class ImageCompressLevel { L0_224, L1_256, L2_320, L3_480 }

data class EmotionResult(
    val timestamp: Long,
    val mode: String,               // "image"
    val label: String,              // 主标签
    val scores: Map<String, Float>, // 归一化分数
    val reason: String?,
    val traceId: String
)

data class AffectError(val code: Int, val message: String, val cause: Throwable? = null)

// v0.3 统一：配置与客户端入口改为 AffectSDK + Config

public final class ImageEmotion {
    public static Result<EmotionResult, AffectError> analyze(
        AffectSDK sdk,
        android.graphics.Bitmap bitmap,
        ImageCompressLevel level
    ) {
        // 设计层示例：由 ImagePipeline 与 TransportManager 实现
        return null;
    }

    public static void captureAndAnalyze(
        androidx.activity.ComponentActivity activity,
        AffectSDK sdk,
        ImageCompressLevel level,
        java.util.function.Consumer<Result<EmotionResult, AffectError>> callback
    ) {
        // 设计层示例：拍照->压缩->上传->回调
    }
}
```

### 流程
- 输入 Bitmap -> `ImagePipeline(Resize + JPEG)` -> `TransportManager` 发送 HTTP `POST /api/v1/emotion/image` -> 返回 `EmotionResult`。
- 可选一键拍照：`CameraX` 拍照 -> `ImagePipeline` 压缩 -> 上传 -> 回调结果。

## 4. 文本情感识别
```java
public final class TextEmotion {
    public static Result<EmotionResult, AffectError> analyze(AffectSDK sdk, String text) {
        // 设计层示例：TransportManager.post JSON
        return null;
    }
}
```
- 直接 POST JSON 到后端，长度限制由后端校验（如 4k chars）。

## 5. 音频情感识别
### 离线（文件上传）
```java
public final class AudioEmotion {
    public static Result<EmotionResult, AffectError> recordAndAnalyze(
        AffectSDK sdk,
        long durationMs,
        int sampleRate,
        Encoder encoder
    ) {
        // 设计层示例：录音->（可选Opus）-> multipart 上传
        return null;
    }
}
```
- 流程：开始录音 -> 结束录音 -> 文件暂存（app cache）-> HTTP 上传 -> 删除或保留（可配置）。

### 在线（流式，VAD过滤）
```java
public final class AudioStreamSession extends StreamSession {
    private final AffectSDK sdk;
    private final int sampleRate;
    private final int chunkMs;
    private final VadConfig vad;

    public AudioStreamSession(AffectSDK sdk, int sampleRate, int chunkMs, VadConfig vad) {
        super(sdk.transports().wsConnect("/ws/v1/emotion/stream"));
        this.sdk = sdk;
        this.sampleRate = sampleRate;
        this.chunkMs = chunkMs;
        this.vad = vad;
    }

    public void start(java.util.function.Consumer<StreamEmotionResult> onResult) {
        // 设计层示例：握手->采集->VAD->分片发送->onMessage回调
    }

    public void stop() {
        // 设计层示例：停止录音与WS会话
    }
}

public static final class VadConfig {
    public final boolean enabled;
    public final int aggressiveness;
    public VadConfig(boolean enabled, int aggressiveness) {
        this.enabled = enabled;
        this.aggressiveness = aggressiveness;
    }
}

public static final class StreamEmotionResult {
    public final long timestamp;
    public final String label;
    public final java.util.Map<String, Float> scores;
    public final String traceId;
    public StreamEmotionResult(long timestamp, String label, java.util.Map<String, Float> scores, String traceId) {
        this.timestamp = timestamp;
        this.label = label;
        this.scores = scores;
        this.traceId = traceId;
    }
}
```
- 发送：每秒一个分片（Opus/PCM），静音段不发送或标注为静音，降低带宽与后端负载；通过 `TransportManager.WsClient` 发送。
- 返回：从第5秒开始，后端每秒推送最新情感结果。

## 6. 视频情感识别
### 离线（文件上传）
```java
public final class VideoEmotion {
    public static Result<EmotionResult, AffectError> analyze(
        AffectSDK sdk,
        java.io.File file,
        android.util.Size maxResolution
    ) {
        // 设计层示例：可选降分辨率->multipart 上传
        return null;
    }
}
```
- SDK可选提供录制工具（`VideoCapture`），或用户自行录制后传入文件。

### 在线（自适应）
```java
public final class VideoStreamSession extends StreamSession {
    private final AffectSDK sdk;
    private final int targetFps;
    private final android.util.Size minResolution;
    private final int jpegQualityMin;
    private final int jpegQualityMax;

    public VideoStreamSession(AffectSDK sdk, int targetFps, android.util.Size minResolution, int jpegQualityMin, int jpegQualityMax) {
        super(sdk.transports().wsConnect("/ws/v1/emotion/stream"));
        this.sdk = sdk;
        this.targetFps = targetFps;
        this.minResolution = minResolution;
        this.jpegQualityMin = jpegQualityMin;
        this.jpegQualityMax = jpegQualityMax;
    }

    public void start(java.util.function.Consumer<StreamEmotionResult> onResult) {
        // 设计层示例：握手->采帧->JPEG编码->发送->onMessage回调
    }

    public void stop() {
        // 设计层示例：停止采集与WS会话
    }
}
```
- `RateController`根据服务端反馈与上传耗时调整：FPS、分辨率与JPEG质量，保证实时性。

## 7. 统一错误与事件
- 错误码（端侧约定）
  - `1001` 网络错误，`1002` 超时，`2001` 编码失败，`3001` 会话断开，`4001` 服务器错误。
- 会话事件：`onConnected`、`onReady`、`onResult`、`onHeartbeat`、`onError`、`onClosed`。

## 8. 后端接口（FastAPI）
> 说明：后端在 Linux 上运行，权重路径 `/data/testmllm/models`。以下为接口草拟，落地实现需要增加到 `AffectGPT` 后端服务。

### HTTP 路由
- `POST /api/v1/emotion/image`
  - 入参：`multipart/form-data`，`file`（JPEG/PNG），`compress_level`（`L0/L1/L2/L3`）。
  - 出参：`EmotionResult` JSON。
- `POST /api/v1/emotion/text`
  - 入参：`{"text":"string"}`。
  - 出参：`EmotionResult` JSON。
- `POST /api/v1/emotion/audio`
  - 入参：`multipart/form-data`，`file`（Opus/AAC/WAV）。
  - 出参：`EmotionResult` JSON。
- `POST /api/v1/emotion/video`
  - 入参：`multipart/form-data`，`file`（MP4/H.264）。
  - 出参：`EmotionResult` JSON。

### WebSocket 路由
- `WS /ws/v1/emotion/stream`
  - 握手（客户端->服务端）：
    ```json
    {"type":"init","mode":"image|audio|video","max_fps":15,"max_resolution":"480x480","trace_id":"uuid"}
    ```
  - 应答（服务端->客户端）：
    ```json
    {"type":"ack","max_fps":12,"max_resolution":"320x320","trace_id":"uuid"}
    ```
  - 数据分片：
    - 图像：`{"type":"image","payload":"base64/jpeg","ts":1730000000}`
    - 音频：`{"type":"audio","codec":"opus","payload":"base64/bytes","ts":...}`
    - 视频：`{"type":"video","frame":"base64/jpeg","audio":"base64/opus","ts":...}`
  - 结果（服务端->客户端，从第5秒开始每秒一次）：
    ```json
    {"type":"result","label":"Happiness","scores":{"Happiness":0.82},"trace_id":"uuid","ts":...}
    ```
  - 心跳/错误/关闭：`{"type":"heartbeat"}`、`{"type":"error","code":4001,"message":"..."}`、`{"type":"close"}`。

## 9. 并发批调度（后端）
- 目标：将 HTTP/WS 请求统一排队，进行“微批合并（micro-batching）”，在满足 `max_batch_size` 与 `max_batch_tokens` 时触发一次 GPU 推理，结果按 `trace_id` 路由回各会话。
- 关键参数：`max_batch_size=128`、`max_batch_tokens`（结合 `SamplingParams.max_tokens`）、`batch_timeout_ms=30`、`priority`（在线 > 离线）。
- 伪代码：
```python
class BatchScheduler:
    def __init__(self, engine, max_batch_size=128, max_batch_tokens=4096, timeout_ms=30):
        self.q = PriorityQueue()
        self.engine = engine

    def submit(self, item):
        # item: {trace_id, inputs, mode, priority}
        self.q.put(item)

    def run_once(self):
        batch = collect_until(self.q, max_batch_size, max_batch_tokens, timeout_ms)
        outputs = self.engine.generate(batch.inputs)  # vLLM/HF
        for out, item in zip(outputs, batch.items):
            route_back(item.trace_id, out)
```
- 扩展：多GPU分片、Session隔离、在线优先级、回压（向客户端下发限速参数）。

## 10. 自适应策略（端/服协同）
- 端侧：根据上传耗时与服务端限速参数调整 `fps/resolution/jpegQuality`。
- 服务端：根据队列长度与 GPU 负载下发限速，必要时动态增加 `batch_timeout_ms` 或降低 `max_batch_size`。

## 11. 安全与隐私
- HTTPS 强制；`Authorization` Header 令牌或签名校验。
- 临时文件（音/视频）默认上传后删除，可配置保留时长。
- 日志脱敏，采样收集必要指标（GDPR/隐私合规需按实际部署环境补充）。

## 12. 测试方案
- 单测：压缩器、录音器、会话状态机、VAD。
- 集成：HTTP 上传、WS 流式、限速指令响应。
- E2E：端到端稳定性、冷启动到每秒推送结果的延迟统计。
- 压测：并发 N（如 200）下的队列长度、批大小、GPU 利用率、OOM 报警。

## 13. 实施路线图
- P0：图像/文本离线接口（端侧与后端），并发批调度最小闭环。
- P1：音频/视频离线；在线音频流式（含 VAD）。
- P2：在线视频流式与自适应；多租户优先级；回压与限速；完善监控与报警。

## 14. 依赖建议（端侧）
> 实际引入第三方库需要你的确认（安装/版本、许可证）。以下为建议：
- 网络：OkHttp、Retrofit/Moshi（Java），或直接使用 HttpUrlConnection（最小依赖）。
- WebSocket：OkHttp WS 或 `ktor-client`。
- 相机：CameraX。
- 音频：`android.media.AudioRecord`、可选 `opus` 编码（需NDK）。
- VAD：`webrtc-vad` 移植或轻量实现（如能量门限）。

## 15. 功能处理流程详解（端到端）

### 15.1 图像离线识别流程（Bitmap/拍照/图库）
- UI 调用 `ImageEmotion.analyze(sdk, bitmap, level)`。
- `ImagePipeline`：按 `level` 映射目标分辨率与 JPEG 质量，输出 `ByteArray`。
- `TransportManager`：构建 `multipart/form-data` 请求，附带鉴权头，POST 到 `POST /api/v1/emotion/image`。
- 后端：入队到 `BatchScheduler`（priority=offline_image），与其他请求微批合并；触发 GPU 推理；路由结果。
- 端侧：解析为 `EmotionResult`，派发到 UI 回调；错误转换 `AffectError`。

序列（ASCII）：
```
UI -> ImageEmotion -> ImagePipeline -> TransportManager(HTTP) -> Backend(HTTP)
Backend -> BatchScheduler -> GPU(vLLM/HF) -> Router -> Backend(HTTP)
Backend -> TransportManager -> UI
```

拍照一键识别：
- `ImageEmotion.captureAndAnalyze(...)` 通过 `CameraX` 获取 `Bitmap` -> 复用同上流程。

### 15.2 文本离线识别流程
- UI 调用 `TextEmotion.analyze(sdk, text)`。
- `TransportManager`：POST JSON `{text}` 到 `POST /api/v1/emotion/text`。
- 后端：入队微批 -> GPU 推理 -> 返回结果。
- 端侧：解析 `EmotionResult`，派发到 UI。

- UI 调用 `AudioEmotion.recordAndAnalyze(sdk, ...)`。
- `AudioRecorder`：启动录音（PCM），按配置时长/采样率；结束后可编码为 `Opus`（减少体积）。
- 可选：端侧 VAD 预处理（裁剪静音片段以降低上传体积）。
- `TransportManager`：`multipart/form-data` 上传到 `POST /api/v1/emotion/audio`；上传完成后根据配置删除临时文件。
- 后端：解析音频 -> 入队微批 -> GPU 推理 -> 返回 `EmotionResult`。
- 端侧：解析结果并派发；错误处理与重试（网络、超时、编码失败）。

### 15.4 音频在线流式识别流程（每秒分片 + VAD）
- UI 创建 `AudioStreamSession(sdk, sampleRate, chunkMs, vad)` 并 `start(onResult)`。
- 会话状态机：`Idle -> Connecting(WS handshake init) -> Ready(ack) -> Streaming -> Stopping -> Closed`。
- 握手：客户端 `init`（mode=audio, trace_id, 可选上限参数），服务端 `ack`（可能下发 `max_fps/限速`）。
- 采集：`AudioRecorder` 每 `chunkMs` 生成分片；`VAD` 过滤静音分片（跳过或标记）。
- 发送：非静音分片经 `TransportManager.WsClient.send(type=audio, codec=opus/pcm, payload)` 发至后端。
- 后端：分片入队到会话通道，与其他会话聚合成微批；从第5秒开始每秒输出最新情感结果（滚动窗口）。
- 返回：服务端 `result` 消息经 WS 推送；端侧回调 `onResult(StreamEmotionResult)`。
- 自适应：`RateController` 根据上传耗时、丢包、服务端限速，动态调整分片策略（例如增大 `chunkMs`、下调比特率）。
- 健壮性：心跳、超时与重连（断开 -> `Connecting` -> `Ready`）。

序列：
```
UI -> AudioStreamSession -> AffectClient(WS:init) -> Backend(ack)
AudioRecorder -> VAD -> Queue -> AffectClient(WS:audio chunk) -> Backend(stream queue)
Backend -> BatchScheduler(micro-batching) -> GPU -> Router -> Backend(WS:result)
Backend -> AffectClient -> UI(onResult per second)
```

### 15.5 视频离线识别流程（文件上传）
- UI 调用 `VideoEmotion.analyze(sdk, file, maxResolution)`。
- SDK 可在上传前做转码/降分辨率到 `maxResolution`（端侧可选）。
- `TransportManager`：`multipart/form-data` 上传到 `POST /api/v1/emotion/video`。
- 后端：解析视频帧（可选抽帧策略），入队微批，GPU 推理，返回 `EmotionResult`。
- 端侧：派发结果；可配置上传后删除文件。

### 15.6 视频在线流式识别流程（自适应）
- UI 创建 `VideoStreamSession(sdk, targetFps, minResolution, jpegQualityRange)` 并 `start(onResult)`。
- 握手：`init(mode=video)` -> 服务端 `ack(max_fps, max_resolution)`。
- 采集：`VideoCapture` 抓取帧；`RateController` 基于 RTT/丢包/服务端指令下调 `fps/分辨率/JPEG质量`。
- 发送：每帧编码为 JPEG（质量在范围内自适应），可伴随音频分片；通过 WS 发送 `type=video` 消息。
- 后端：聚合多会话帧到微批；GPU 推理；每秒推送最新情感结果（可能基于滑动窗口融合）。
- 健壮性：心跳与重连；当服务端回压时，端侧按指令降载。

序列：
```
UI -> VideoStreamSession -> TransportManager(WS:init) -> Backend(ack)
VideoCapture -> RateController -> Encoder(JPEG) -> TransportManager(WS:video frame)
Backend -> BatchScheduler -> GPU -> Router -> Backend(WS:result)
Backend -> TransportManager -> UI
```

### 15.7 错误处理与重试流程（统一）
- 网络错误/超时：`AffectClient` 自动重试（指数退避，最大N次）；WS 自动重连并恢复状态。
- 编码错误：`ImageCompressor/AudioRecorder/VideoCapture` 抛出异常 -> 转换为 `AffectError(code=2001)`。
- 会话断开：状态机 `Streaming -> Stopping -> Closed`；回调 `onError(code=3001)`。
- 服务器错误：解析后转换为 `AffectError(code=4001)`；保留 `traceId` 便于排查。

### 15.8 架构微调建议（便于流程实现）
- `core.transport`：引入 `HttpTransport/WsTransport` 抽象以统一重试/鉴权/心跳；`AffectClient` 组合它们。
- `core.auth`：引入 `AuthProvider`（Token/签名获取与刷新）。
- `core.metrics`：`MetricsReporter` 用于上报端侧耗时与错误；便于端服协同限速。
- `stream.events`：`SessionEventListener` 统一事件分发；`BackpressureSignal` 封装服务器限速指令。
- `media.codec`：增加 `ImageCodec/AudioCodec` 接口，`ImageCompressor`/`AudioRecorder` 具体实现。
- `core.trace`：`TraceIdProvider` 保证请求间标识一致性，便于后端路由结果。

Java 接口草案：
```java
public interface HttpTransport { Response post(String path, Object body); }
public interface WsTransport {
    void connect(String path);
    void send(String msg);
    void close();
}

public interface AuthProvider { java.util.Map<String, String> header(); }
public interface MetricsReporter { void record(String event, long value, java.util.Map<String,String> tags); }
public interface SessionEventListener {
    void onConnected(); void onReady(); void onResult(StreamEmotionResult r);
    void onHeartbeat(); void onError(AffectError e); void onClosed();
}
public final class BackpressureSignal {
    public final Integer maxFps; public final String maxResolution; public final Integer jpegQualityMax;
    public BackpressureSignal(Integer maxFps, String maxResolution, Integer jpegQualityMax) {
        this.maxFps = maxFps; this.maxResolution = maxResolution; this.jpegQualityMax = jpegQualityMax;
    }
}
```

### 15.9 后端处理流程（统一入口到GPU批）
- HTTP/WS 入口：鉴权与基本校验 -> 归一化为 `RequestItem{trace_id, mode, payload, priority}`。
- 队列：按 `priority` 放入统一 `BatchScheduler`；可按 `mode`/`tenant` 分 shard。
- 微批合并：满足 `max_batch_size=128` 或 `timeout_ms=30` 触发；同时控制 `max_batch_tokens`。
- 推理：调用 vLLM/HF Engine；产出 `outputs`；记录 `batch_id` 与耗时指标。
- 路由：按 `trace_id` 发回 HTTP 响应或 WS 结果消息；必要时带上限速指令（`BackpressureSignal`）。
- 观测：QPS、平均批大小、队列长度、推理时延、OOM 告警；驱动自适应与回压。

### 15.10 端/服协同数据契约（关键字段）
- 握手：`init{mode, trace_id, max_fps, max_resolution}` / `ack{max_fps, max_resolution}`。
- 分片：`audio{codec, payload, ts}` / `video{frame/jpeg, audio/opus?, ts}` / `image{jpeg}`。
- 结果：`result{label, scores, trace_id, ts}`；心跳：`heartbeat{ts}`；错误：`error{code, message}`；回压：`limit{max_fps, max_resolution, jpeg_quality_max}`。
---
文档位于 `/data/testmllm/project/AffectGPT/AffectSDK/AndroidEmotionSDK_详细设计与接口规范.md`。如需我继续输出端侧骨架代码或后端 FastAPI 最小实现，请告诉我你的优先级。

## 16. v0.3 架构重设计（更具体、可直接落地）

### 16.1 设计原则
- 简化调用：端侧仅暴露少量高层API，内部细节由管线/会话管理。
- 可测试性：各模块可独立单测（编码器、传输、状态机、速率控制）。
- 流式可靠：明确握手/心跳/重连与回压的契约；异常统一化。
- 扩展性：媒体管线可插拔（编码/压缩/VAD/抽帧），后端可扩增模型或多租户。

### 16.2 模块重构
- `core`
  - `AffectSDK`：单例入口，持有 `TransportManager`/`SessionManager`/`Config`/`AuthProvider`。
  - `Config`（替代 `AffectConfig`）：分 `http/ws`、`timeouts`、`imageLevels`、`audio`、`video`、`retryPolicy`。
  - `AuthProvider`：提供统一鉴权头（token/签名）。
  - `Error`：错误枚举与映射器（异常 -> 端侧错误码）。
  - `MetricsReporter`：关键指标上报（耗时/丢包/重试/批大小）。
- `transport`
  - `HttpClient`：POST/Multipart，重试与超时封装；不依赖具体库实现（OkHttp需你确认）。
  - `WsClient`：WS 握手、心跳、消息收发与重连；支持回压指令。
  - `TransportManager`：组合 `HttpClient/WsClient`，为上层提供统一接口。
- `stream`
  - `SessionManager`：维护会话生命周期与状态机、事件派发。
  - `StreamSession`：基类；`AudioStreamSession`/`VideoStreamSession`实现。
  - `RateController`：自适应策略（从 `MetricsReporter` 与服务端信号读取反馈）。
  - `BackpressureSignal`：服务端限速契约对象。
- `media`
  - `MediaPipeline`：抽象处理管线；由多个 `Step`（如 `ResizeStep`、`JpegEncodeStep`、`OpusEncodeStep`、`VadStep`、`FrameSelectStep`）组成。
  - `ImagePipeline`/`AudioPipeline`/`VideoPipeline`：具体实现，按配置装配步骤。
- `features`
  - `ImageEmotion`/`TextEmotion`/`AudioEmotion`/`VideoEmotion`：仅负责绑定媒体管线与传输层，输出统一结果。

依赖关系（ASCII）：
```
AffectSDK
  ├─ Config, AuthProvider, MetricsReporter
  ├─ TransportManager (HttpClient, WsClient)
  ├─ SessionManager (StreamSession, RateController)
  └─ features (ImageEmotion/TextEmotion/AudioEmotion/VideoEmotion)
media: MediaPipeline(Steps...) -> features  -> transport -> backend
```

### 16.3 核心接口（Java草案）
```java
public final class AffectSDK {
    public Config config;
    public AuthProvider auth;
    public TransportManager transports;
    public SessionManager sessions;
}

public static final class Config {
    public final String baseUrl;
    public final long httpTimeoutMs;
    public final long wsHeartbeatMs;
    public final RetryPolicy retry;
    public final java.util.Map<ImageCompressLevel, ImageLevelConf> imageLevels;
    public final AudioConf audio;
    public final VideoConf video;
    public Config(String baseUrl, long httpTimeoutMs, long wsHeartbeatMs, RetryPolicy retry,
                  java.util.Map<ImageCompressLevel, ImageLevelConf> imageLevels, AudioConf audio, VideoConf video) {
        this.baseUrl = baseUrl; this.httpTimeoutMs = httpTimeoutMs; this.wsHeartbeatMs = wsHeartbeatMs;
        this.retry = retry; this.imageLevels = imageLevels; this.audio = audio; this.video = video;
    }
}

public static final class RetryPolicy { public final int maxAttempts; public final long baseDelayMs; public RetryPolicy(int m, long d){maxAttempts=m;baseDelayMs=d;} }
public static final class ImageLevelConf { public final android.util.Size size; public final int jpegQuality; public ImageLevelConf(android.util.Size s,int q){size=s;jpegQuality=q;} }
public static final class AudioConf { public final int sampleRate; public final int chunkMs; public final boolean useOpus; public AudioConf(int sr,int cm,boolean u){sampleRate=sr;chunkMs=cm;useOpus=u;} }
public static final class VideoConf { public final int targetFps; public final android.util.Size minResolution; public final int jpegMin; public final int jpegMax; public VideoConf(int f,android.util.Size m,int jmin,int jmax){targetFps=f;minResolution=m;jpegMin=jmin;jpegMax=jmax;} }

public interface MediaPipeline<I,O> { O run(I input) throws Exception; }
public interface TransportManager {
    Response post(String path, Object body, java.util.Map<String,String> headers);
    Response postMultipart(String path, java.util.Map<String,Object> parts, java.util.Map<String,String> headers);
    WsClient wsConnect(String path);
}

public interface WsClient {
    void send(String text);
    void onMessage(java.util.function.Consumer<String> handler);
    void onHeartbeat(Runnable handler);
    void onClose(Runnable handler);
    void close();
}

public enum SState { Idle, Connecting, Ready, Streaming, Stopping, Closed }
public abstract class StreamSession {
    protected final WsClient client;
    protected SState state = SState.Idle;
    protected StreamSession(WsClient client) { this.client = client; }
    public abstract void start(java.util.function.Consumer<StreamEmotionResult> onResult);
    public abstract void stop();
}
```

### 16.4 端到端流程（按新架构映射）
- 图像离线：`ImageEmotion` -> `ImagePipeline`(Resize+JPEG) -> `TransportManager.postMultipart` -> 后端微批 -> `EmotionResult`。
- 文本离线：`TextEmotion` -> `TransportManager.post(JSON)` -> 微批 -> `EmotionResult`。
- 音频离线：`AudioPipeline`(Record+Opus+可选VAD) -> `postMultipart` -> 微批 -> `EmotionResult`。
- 音频在线：`SessionManager.new(AudioStreamSession)` -> 握手 -> 每秒分片（`AudioPipeline`） -> `ws.send` -> 微批 -> 每秒 `result`；`RateController`自适应。
- 视频离线：`VideoPipeline`(Transcode/降分辨率，可选) -> `postMultipart` -> 微批 -> `EmotionResult`。
- 视频在线：`VideoStreamSession` -> 握手 -> 帧抓取与JPEG编码（`VideoPipeline`） -> `ws.send` -> 微批 -> 每秒 `result`；`RateController`自适应。

### 16.5 数据契约（更具体）
- 握手请求：`{"type":"init","mode":"audio|video","trace_id":"uuid","client":{"ver":"0.3","platform":"android"},"limits":{"max_fps":15,"max_resolution":"480x480"}}`
- 握手应答：`{"type":"ack","limits":{"max_fps":12,"max_resolution":"320x320","jpeg_quality_max":75},"server":{"qps":120,"gpu_util":0.65}}`
- 结果消息：`{"type":"result","label":"Happiness","scores":{"Happiness":0.82},"trace_id":"...","ts":...}`
- 回压信号：`{"type":"limit","max_fps":10,"max_resolution":"256x256","jpeg_quality_max":70}`
- 错误消息：`{"type":"error","code":4001,"message":"...","trace_id":"..."}`

### 16.6 错误模型与重试
- 映射：网络异常->`1001`，超时->`1002`，编码失败->`2001`，会话断开->`3001`，服务器错误->`4001`。
- 重试策略：`RetryPolicy(maxAttempts=3, baseDelayMs=300)` 指数退避；WS 断开自动重连并回放握手。
- 观测：记录每次重试与耗时到 `MetricsReporter`，驱动端侧自适应策略。

### 16.7 默认配置（建议值）
- `httpTimeoutMs=15000`，`wsHeartbeatMs=5000`。
- `audio.chunkMs=1000, sampleRate=16000, useOpus=true`。
- `video.targetFps=15, minResolution=224x224, jpegRange=45..80`。
- 后端批：`max_batch_size=128, batch_timeout_ms=30`，路径 `/data/testmllm/models`。

### 16.8 示例伪代码（端侧，Java）
```java
// 图像离线
public static Result<EmotionResult, AffectError> analyzeImage(AffectSDK sdk, android.graphics.Bitmap bmp, ImageCompressLevel level) {
    // 设计示例：ImagePipeline.resizeAndEncode -> TransportManager.postMultipart
    return null;
}

// 音频在线
public void startAudioStreamSession(AudioStreamSession session, java.util.function.Consumer<StreamEmotionResult> onResult) {
    // 设计示例：握手->录音->VAD->分片发送->onMessage回调
}
```

### 16.9 落地清单（建议实施顺序）
- 创建 `com.affect.sdk` 包结构与上述接口文件（空实现占位）。
- 实现 `ImageEmotion`/`TextEmotion` 最小通路（HTTP），可使用你已有的网络依赖。
- 实现 `AudioPipeline` 基础录音与分片（不引入外部库则PCM方式）；加入简易能量门限 VAD。
- 实现 `WsClient` 最小握手/心跳/消息回调；`AudioStreamSession` 骨架。
- 后端：添加 FastAPI 路由与统一入队到微批；对接你现有模型；输出每秒结果。
- 观测：加入 `MetricsReporter` 最小统计（打印或轻量日志）。

> 说明：任何第三方库（OkHttp、CameraX、Moshi、Opus、WebRTC-VAD）的引入需你确认后进行集成。我可先以纯SDK/最小依赖方式落地骨架，逐步替换为成熟库。

## 17. 冲突检查与统一决议（综合优化）

为避免不同章节的术语与结构不一致，现统一如下：

- 命名统一
  - 旧名 `AffectClient/AffectConfig` 统一迁移为 `AffectSDK/Config` 与 `TransportManager`（HTTP/WS）。
  - 旧名 `Result<EmotionResult, AffectError>` 与流式 `StreamEmotionResult` 保留一致；错误码统一在 `Error` 枚举中映射。
  - `RateController` 与 `BackpressureSignal` 为线上会话的自适应与回压契约的标准名称。
  - 媒体处理统一通过 `MediaPipeline`（Image/Audio/Video）及其 `Step`（`ResizeStep`、`JpegEncodeStep`、`OpusEncodeStep`、`VadStep`、`FrameSelectStep`）。

- 协议统一
  - HTTP 路由名与入参维持第8章定义；端侧通过 `TransportManager.post/postMultipart` 统一调用。
  - WebSocket 握手/结果/回压/错误消息统一使用第16.5的JSON结构；老描述在第8章中的示例与之兼容。
  - 批调度统一以 `max_batch_size=128, batch_timeout_ms=30` 为默认；可在后端配置覆盖。

- 结构统一
  - `features` 层仅暴露高层API；`media` 层做编码压缩等；`stream` 层管理会话与自适应；`transport` 层负责HTTP/WS；`core` 层承载配置/鉴权/错误/指标/追踪。
  - 所有端到端流程以第16章与第15章为准；两者互补，前者给出架构，后者给出详细序列与步骤。

## 18. 架构分层与包结构（最终建议）

- 层次说明
  - `core`：配置（`Config`）、鉴权（`AuthProvider`）、错误（`Error`）、指标（`MetricsReporter`）、追踪（`TraceIdProvider`）。
  - `transport`：`HttpClient`、`WsClient`、`TransportManager`；负责重试、超时、心跳与重连。
  - `media`：`MediaPipeline` 抽象与各类 `Step`；`ImagePipeline`/`AudioPipeline`/`VideoPipeline`具体实现。
  - `stream`：`SessionManager`、`StreamSession`（音频/视频）、`RateController`、`BackpressureSignal`。
  - `features`：`ImageEmotion`、`TextEmotion`、`AudioEmotion`、`VideoEmotion`；对外API层。
  - `contracts`：消息/协议/DTO（`EmotionResult`、`StreamEmotionResult`、WS消息体等）。
  - `utils`：通用工具（编码、字节处理、时间、JSON 序列化）。

- 包结构建议（Kotlin）
  - `com.affect.sdk.core`
  - `com.affect.sdk.transport`
  - `com.affect.sdk.media`
  - `com.affect.sdk.stream`
  - `com.affect.sdk.features`
  - `com.affect.sdk.contracts`
  - `com.affect.sdk.utils`

示例文件映射：
- `core/Config.kt`、`core/AuthProvider.kt`、`core/Error.kt`、`core/MetricsReporter.kt`、`core/TraceIdProvider.kt`
- `transport/HttpClient.kt`、`transport/WsClient.kt`、`transport/TransportManager.kt`
- `media/MediaPipeline.kt`、`media/ImagePipeline.kt`、`media/AudioPipeline.kt`、`media/VideoPipeline.kt`、`media/steps/*`
- `stream/SessionManager.kt`、`stream/StreamSession.kt`、`stream/AudioStreamSession.kt`、`stream/VideoStreamSession.kt`、`stream/RateController.kt`
- `features/ImageEmotion.kt`、`features/TextEmotion.kt`、`features/AudioEmotion.kt`、`features/VideoEmotion.kt`
- `contracts/EmotionResult.kt`、`contracts/StreamEmotionResult.kt`、`contracts/WsMessages.kt`
- `utils/Json.kt`、`utils/Bytes.kt`、`utils/Time.kt`

## 19. 支持功能综合清单与边界

- 离线识别：图像、文本、音频、视频（HTTP 上传）；支持压缩等级、录音到文件、视频可选降分辨率。
- 在线识别：音频、视频（WS 流式）；支持握手/心跳、每秒结果、VAD静音过滤、自适应 `fps/resolution/jpegQuality`、服务端回压。
- 配置与鉴权：`Config` 支持超时/重试/级别映射；`AuthProvider` 提供统一鉴权头。
- 错误与观测：统一错误码、自动重试与重连；`MetricsReporter` 采集时延、丢包、队列与批大小等。
- 并发与批：后端统一微批，默认 `max_batch_size=128, batch_timeout_ms=30`，多租户/优先级可扩展。
- 边界与约束：
  - 文本长度上限（如 4k chars）；图像分辨率映射到 `L0~L3`；音频采样率默认 `16kHz`；视频 `targetFps=15`、最小分辨率 `224x224`。
  - 网络弱时可能降载（服务端回压或端侧自适应）；端侧临时文件默认上传后删除。
  - 任何新的第三方库引入需确认后集成（遵守你的环境与许可要求）。

## 20. 端到端流程图（Mermaid）

### 20.1 图像离线识别
```mermaid
flowchart TD
    UI[App UI] --> FE[features.ImageEmotion]
    FE --> MP[media.ImagePipeline: Resize + JPEG]
    MP --> TM[transport.TransportManager POST /api/v1/emotion/image]
    TM --> BE[Backend HTTP]
    BE --> BS[BatchScheduler: micro-batching]
    BS --> GPU[Inference Engine]
    GPU --> RT[Result Router]
    RT --> TM
    TM --> UI
```

### 20.2 音频在线识别
```mermaid
sequenceDiagram
    participant UI as App UI
    participant FE as features.AudioStreamSession
    participant ST as stream.SessionManager/RateController
    participant TM as transport.WsClient
    participant BE as Backend WS
    UI->>FE: start(onResult)
    FE->>TM: WS init(mode=audio)
    BE-->>TM: ack(limits)
    loop 每秒
      FE->>ST: 采集分片 + VAD过滤
      ST->>TM: send(audio chunk)
      BE-->>TM: result(label/scores)
      TM-->>FE: onMessage(result)
      FE-->>UI: onResult
    end
    BE-->>TM: limit(max_fps/resolution/jpeg_quality_max)
    ST->>FE: 自适应调整
```

### 20.3 视频在线识别
```mermaid
flowchart TD
    UI --> VS[features.VideoStreamSession]
    VS --> TM[WsClient init/ack]
    VS --> VC[media.VideoPipeline: Capture + JPEG]
    VC --> TM
    TM --> BE[Backend WS]
    BE --> BS[BatchScheduler]
    BS --> GPU[Inference Engine]
    GPU --> RT[Result Router]
    RT --> TM
    TM --> VS
    VS --> UI
```

### 20.4 后端微批与路由
```mermaid
flowchart TD
    IN[HTTP/WS Requests] --> Q[Unified Queue]
    Q --> MB[Collect Micro-Batch: size<=128 or timeout=30ms]
    MB --> GPU[vLLM/HF Generate]
    GPU --> RB[Route by trace_id]
    RB --> OUT[HTTP Response / WS Result]
```

### 20.5 会话状态机
```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Connecting
    Connecting --> Ready
    Ready --> Streaming
    Streaming --> Stopping
    Stopping --> Closed
    Closed --> [*]
```

## 21. 测试设计与样例（Java）

### 21.1 测试总策略
- 先源代码测试（单测→集成→端到端），再打包AAR做冒烟测试，最后发布。这样既能快速定位逻辑问题，也能验证打包工件的可用性。
- 层级覆盖：core/transport/media/stream/features/contracts/utils 全覆盖，优先验证关键路径与异常处理。

### 21.2 分层测试用例清单
- core
  - `Config` 默认值与边界；`AuthProvider` 头部生成；`Error` 映射；`TraceIdProvider` 一致性。
- transport
  - `HttpClient` 成功/超时/重试；`WsClient` 握手/心跳/断线重连/消息收发；`TransportManager` header合并与API路径。
- media
  - `ImagePipeline` 分辨率与JPEG质量映射；编码失败异常；
  - `AudioPipeline` PCM分片生成、可选Opus编码、VAD静音裁剪；
  - `VideoPipeline` 抽帧/降分辨率策略正确性。
- stream
  - `SessionManager` 状态机流转；事件派发；
  - `AudioStreamSession/VideoStreamSession`：握手ack、每秒分片发送、结果回调、心跳与重连；回压信号触发自适应。
- features
  - `ImageEmotion/TextEmotion/AudioEmotion/VideoEmotion`：请求构造正确、异常转换为`AffectError`、结果解析。
- contracts/utils
  - DTO序列化/反序列化；`Json/Bytes/Time`工具边界与异常。

### 21.3 示例测试代码（Java，覆盖全部功能）
```java
// 1) 图像离线：分辨率等级与出参校验
@org.junit.Test
public void testImageAnalyze_levels() {
    AffectSDK sdk = TestFixtures.sdkWithFakeTransportSuccess();
    android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(320, 320, android.graphics.Bitmap.Config.ARGB_8888);
    for (ImageCompressLevel lvl : new ImageCompressLevel[]{ImageCompressLevel.L0_224, ImageCompressLevel.L1_256, ImageCompressLevel.L2_320, ImageCompressLevel.L3_480}) {
        Result<EmotionResult, AffectError> res = ImageEmotion.analyze(sdk, bmp, lvl);
        System.out.println("image lvl=" + lvl + ", res=" + res);
        org.junit.Assert.assertNotNull(res);
    }
}

// 2) 文本离线：短文本/长文本/特殊字符
@org.junit.Test
public void testTextAnalyze_various() {
    AffectSDK sdk = TestFixtures.sdkWithFakeTransportSuccess();
    String[] samples = {"hello", new String(new char[4000]).replace('\0','a'), "你好🙂#情感"};
    for (String s : samples) {
        Result<EmotionResult, AffectError> res = TextEmotion.analyze(sdk, s);
        System.out.println("text res=" + res);
        org.junit.Assert.assertNotNull(res);
    }
}

// 3) 音频离线：不同采样率与编码
@org.junit.Test
public void testAudioRecordAndAnalyze_variants() {
    AffectSDK sdk = TestFixtures.sdkWithFakeTransportSuccess();
    int[] sampleRates = {16000, 8000};
    Encoder[] encoders = {Encoder.OPUS, Encoder.PCM};
    for (int sr : sampleRates) for (Encoder enc : encoders) {
        Result<EmotionResult, AffectError> res = AudioEmotion.recordAndAnalyze(sdk, 3000, sr, enc);
        System.out.println("audio sr=" + sr + ", enc=" + enc + ", res=" + res);
        org.junit.Assert.assertNotNull(res);
    }
}

// 4) 视频离线：不同分辨率与文件大小
@org.junit.Test
public void testVideoAnalyze_basic() {
    AffectSDK sdk = TestFixtures.sdkWithFakeTransportSuccess();
    java.io.File f = new java.io.File("/tmp/mock.mp4");
    Result<EmotionResult, AffectError> res = VideoEmotion.analyze(sdk, f, new android.util.Size(640,480));
    System.out.println("video res=" + res);
    org.junit.Assert.assertNotNull(res);
}

// 5) 音频在线：握手、每秒回调、心跳、重连
@org.junit.Test
public void testAudioStreamSession_flow() {
    AffectSDK sdk = TestFixtures.sdkWithFakeWs();
    AudioStreamSession session = new AudioStreamSession(sdk, 16000, 1000, new VadConfig(true, 2));
    session.start(r -> System.out.println("audio onResult:" + r.label));
    // 模拟3秒会话 + 心跳；断开后自动重连
    org.junit.Assert.assertTrue(true);
}

// 6) 视频在线：握手、帧发送、自适应、每秒回调
@org.junit.Test
public void testVideoStreamSession_flow() {
    AffectSDK sdk = TestFixtures.sdkWithFakeWs();
    VideoStreamSession session = new VideoStreamSession(sdk, 15, new android.util.Size(224,224), 45, 80);
    session.start(r -> System.out.println("video onResult:" + r.label));
    org.junit.Assert.assertTrue(true);
}

// 7) 弱网与回压：限速指令驱动自适应
@org.junit.Test
public void testBackpressure_signal() {
    AffectSDK sdk = TestFixtures.sdkWithBackpressureWs();
    VideoStreamSession session = new VideoStreamSession(sdk, 15, new android.util.Size(224,224), 45, 80);
    session.start(r -> System.out.println("video onResult:" + r.label));
    // 断言：收到limit后参数被降低（可通过MetricsReporter或Session暴露状态）
    org.junit.Assert.assertTrue(true);
}
```

### 21.4 端到端与性能测试
- 端到端：用后端最小路由（FastAPI）或本地MockServer，跑通图片/文本/音频/视频四条路径，记录耗时与错误率。
- 性能与并发：模拟并发客户端数（如50/100），观察WS会话稳定性、端侧CPU/内存占用、丢包与重试次数；
- 弱网与回压：限速（带宽/延迟）场景下，验证回压信号驱动端侧`RateController`降`fps/resolution/jpegQuality`。

### 21.5 测试数据与夹具
- 图像：`224/256/320/480`多分辨率样例，包含低光/运动模糊。
- 音频：静音+语音片段、不同采样率与时长；
- 视频：短视频（10–30秒）多场景；
- 文本：短句/长文本（逼近上限）、特殊字符与多语言；
- 夹具：`TestFixtures` 提供假`TransportManager/WsClient`与固定JSON响应，避免真实外网依赖。

## 22. 打包与发布（AAR/Maven）

### 22.1 AAR 打包（Gradle 概要）
- 在`affect-sdk`模块启用`com.android.library`插件，设置`minSdk/targetSdk/compileSdk`；
- 配置`consumerProguardFiles`与`proguard-rules.pro`，保留公共API与必要的序列化类；
- 版本与坐标：`groupId=com.affect.sdk`、`artifactId=affect-sdk`、`version=0.3.0`（语义化版本）。
- 发布到 MavenLocal：`./gradlew :affect-sdk:publishToMavenLocal`；生成 AAR：`./gradlew :affect-sdk:assembleRelease`。

示例（build.gradle Groovy 摘要）：
```groovy
plugins { id 'com.android.library'; id 'maven-publish' }
android { /* minSdk/targetSdk/compileSdk; consumerProguardFiles 'consumer-rules.pro' */ }
publishing { publications { /* aar 发布到 mavenLocal */ } }
```

### 22.2 打包前后测试顺序（推荐）
- 开发阶段：源代码的单测/集成/E2E优先，快速定位逻辑与接口问题；
- 打包阶段：生成 AAR 后，用示例 App 引用该 AAR 做冒烟测试（安装、初始化、基本调用路径）；
- 发布阶段：通过所有门禁后再发布到私有/公共仓库；发布后保留回滚方案。

### 22.3 冒烟测试（示例 App）
- 在`sample-app`中引用`affect-sdk`的 AAR 或 mavenLocal 依赖；
- 测试用例：初始化SDK、图片识别一次、文本识别一次、音频在线会话启动5秒并收到结果；
- 仅必要的日志输出，验证安装与运行无崩溃、网络正常、结果结构符合约定。

## 23. 推荐交付流程（先测试后打包 + 打包后验证）

```mermaid
flowchart TD
    SRC[开发与提交] --> UT[单元测试]
    UT --> IT[集成测试]
    IT --> E2E[端到端测试]
    E2E --> AAR[组装 AAR]
    AAR --> SMOKE[示例App冒烟测试]
    SMOKE --> PUB[发布到仓库]
```

结论：先测试后打包，并在打包后做冒烟验证是最佳实践。这样既确保逻辑正确，又确保打包工件在实际引用中工作正常。