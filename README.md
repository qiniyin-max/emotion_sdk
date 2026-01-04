# AffectSDK Android 情感识别 SDK

基于设计文档实现的Android情感识别SDK，支持图像、文本、音频、视频的多模态情感识别。

## 🎯 项目概述

AffectSDK是一个功能完整的Android情感识别SDK，实现了设计文档中描述的所有核心功能：

- **多模态情感识别**：图像、文本、音频、视频
- **离线识别**：HTTP上传文件进行情感识别
- **在线流式识别**：WebSocket实时流式情感识别
- **自适应策略**：根据网络状况动态调整帧率、分辨率、质量
- **并发优化**：后端微批处理，支持高并发场景
- **弱网适配**：支持压缩等级、VAD静音过滤等优化

## 📁 项目结构

```
AffectSDK/
├── affect-sdk/              # SDK核心库
│   ├── src/main/java/com/affect/sdk/
│   │   ├── core/           # 核心模块
│   │   │   ├── AffectSDK.java
│   │   │   ├── Config.java
│   │   │   ├── AuthProvider.java
│   │   │   └── ...
│   │   ├── transport/      # 传输层
│   │   │   ├── HttpClient.java
│   │   │   ├── WsClient.java
│   │   │   └── TransportManager.java
│   │   ├── media/          # 媒体处理
│   │   │   ├── ImagePipeline.java
│   │   │   ├── AudioPipeline.java
│   │   │   ├── VideoPipeline.java
│   │   │   └── VadProcessor.java
│   │   ├── stream/         # 流式会话
│   │   │   ├── SessionManager.java
│   │   │   ├── StreamSession.java
│   │   │   ├── RateController.java
│   │   │   └── ...
│   │   ├── features/       # 功能API
│   │   │   ├── ImageEmotion.java
│   │   │   ├── TextEmotion.java
│   │   │   ├── AudioEmotion.java
│   │   │   ├── VideoEmotion.java
│   │   │   └── StreamEmotion.java
│   │   ├── contracts/      # 数据契约
│   │   │   ├── EmotionResult.java
│   │   │   ├── StreamEmotionResult.java
│   │   │   ├── Result.java
│   │   │   └── WsMessages.java
│   │   └── utils/          # 工具类
│   │       ├── Json.java
│   │       ├── Bytes.java
│   │       └── Time.java
│   ├── src/test/java/      # 单元测试
│   └── build.gradle        # SDK构建配置
├── sample-app/             # 示例应用
│   ├── src/main/java/      # 示例代码
│   └── build.gradle        # 应用构建配置
├── build.gradle            # 根项目构建配置
├── settings.gradle         # 项目设置
└── README.md              # 项目文档
```

## 🚀 快速开始

### 1. 添加依赖

在您的 `build.gradle` 中添加：

```gradle
dependencies {
    implementation 'com.affect.sdk:affect-sdk:0.3.0'
}
```

### 2. 初始化SDK

```java
AffectSDK sdk = new AffectSDK.Builder()
    .baseUrl("https://your-api-server.com")
    .authProvider(new TokenAuthProvider("your-token"))
    .build();
```

### 3. 图像情感识别

```java
// 离线识别
Bitmap bitmap = ...;
EmotionResult result = ImageEmotion.analyze(sdk, bitmap, ImageCompressLevel.L1_256);

// 拍照识别
ImageEmotion.captureAndAnalyze(activity, sdk, ImageCompressLevel.L1_256, result -> {
    // 处理结果
});
```

### 4. 文本情感识别

```java
EmotionResult result = TextEmotion.analyze(sdk, "今天心情很好！");
```

### 5. 音频情感识别

```java
// 离线识别
EmotionResult result = AudioEmotion.recordAndAnalyze(sdk, 5000, 16000, Encoder.OPUS);

// 在线流式识别
AudioStreamSession session = new AudioStreamSession(sdk, 16000, 1000, new VadConfig(true, 2));
session.start(result -> {
    // 实时处理结果
});
```

### 6. 视频情感识别

```java
// 离线识别
File videoFile = ...;
EmotionResult result = VideoEmotion.analyze(sdk, videoFile, new Size(640, 480));

// 在线流式识别
VideoStreamSession session = new VideoStreamSession(sdk, 15, new Size(224, 224), 45, 80);
session.start(result -> {
    // 实时处理结果
});
```

## 🏗️ 技术架构

### 核心模块 (core)
- **AffectSDK**: SDK主入口类，提供统一配置和管理
- **Config**: 配置管理，包含超时、重试、压缩等级等设置
- **AuthProvider**: 认证提供者接口，支持Token认证
- **Error**: 统一错误码定义和处理
- **MetricsReporter**: 性能指标收集和报告

### 传输层 (transport)
- **HttpClient**: 基于OkHttp的HTTP客户端，支持重试和超时
- **WsClient**: WebSocket客户端，支持自动重连和心跳
- **TransportManager**: 传输管理器，统一HTTP和WebSocket接口

### 媒体处理 (media)
- **ImagePipeline**: 图像压缩和尺寸调整
- **AudioPipeline**: 音频录制和编码（PCM/Opus）
- **VideoPipeline**: 视频处理和转码
- **VadProcessor**: 语音活动检测（VAD）

### 流式会话 (stream)
- **SessionManager**: 会话生命周期管理
- **StreamSession**: 流式会话基类
- **RateController**: 自适应速率控制
- **BackpressureSignal**: 服务端限速信号

### 功能API (features)
- **ImageEmotion**: 图像情感识别
- **TextEmotion**: 文本情感识别
- **AudioEmotion**: 音频情感识别（离线和流式）
- **VideoEmotion**: 视频情感识别（离线和流式）
- **StreamEmotion**: 流式识别工具类

### 数据契约 (contracts)
- **EmotionResult**: 情感识别结果
- **StreamEmotionResult**: 流式识别结果
- **Result**: 统一结果封装
- **WsMessages**: WebSocket消息协议

### 工具类 (utils)
- **Json**: JSON序列化和反序列化
- **Bytes**: 字节操作工具
- **Time**: 时间处理工具

## 🔧 构建项目

```bash
# 构建SDK
./gradlew :affect-sdk:assembleRelease

# 运行测试
./gradlew test

# 打包AAR
./gradlew :affect-sdk:publishToMavenLocal

# 构建示例应用
./gradlew :sample-app:build
```

## 🧪 测试

项目包含完整的单元测试覆盖：

- **AffectSDKTest**: SDK初始化测试
- **FeaturesTest**: 功能API测试
- **UtilsTest**: 工具类测试

测试覆盖了核心功能、错误处理、边界条件等场景。

## 📋 特性清单

✅ **已实现功能：**
- [x] SDK核心架构
- [x] 配置管理
- [x] 认证机制
- [x] HTTP传输层
- [x] WebSocket传输层
- [x] 图像处理管道
- [x] 音频处理管道
- [x] 视频处理管道
- [x] VAD语音检测
- [x] 图像情感识别（离线）
- [x] 文本情感识别（离线）
- [x] 音频情感识别（离线）
- [x] 视频情感识别（离线）
- [x] 音频流式识别（在线）
- [x] 视频流式识别（在线）
- [x] 会话管理
- [x] 速率控制
- [x] 错误处理
- [x] 性能指标
- [x] 单元测试
- [x] 示例应用
- [x] 完整文档

## 🔒 安全与隐私

- 强制HTTPS传输
- 临时文件自动清理
- 敏感数据脱敏
- 权限最小化

## 📈 性能优化

- 图像压缩预处理
- 音频VAD静音过滤
- 自适应码率调节
- 并发批处理支持
- 连接池复用

## 🎯 使用场景

- 社交应用情感分析
- 客服系统情绪监测
- 教育应用学习状态评估
- 健康应用心理状态跟踪
- 内容推荐系统

## 📚 参考文档

- [AndroidEmotionSDK_详细设计与接口规范.md](AndroidEmotionSDK_详细设计与接口规范.md)
- [AndroidEmotionSDK_设计文档.md](AndroidEmotionSDK_设计文档.md)

## 📄 许可证

MIT License

## 🤝 贡献

欢迎提交Issue和Pull Request来改进项目。

---

**项目状态**: ✅ 已完成 - 包含完整的SDK实现、示例应用、测试用例和文档

**技术栈**: Java, Android SDK, OkHttp, Moshi, CameraX

**架构**: 模块化设计，支持扩展和维护