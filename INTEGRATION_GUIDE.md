# Android Emotion SDK 集成指南

## 快速开始

### 1. 添加依赖

#### 方式一：本地AAR集成
```gradle
dependencies {
    implementation files('libs/affect-sdk-release.aar')
}
```

#### 方式二：Maven集成
```gradle
dependencies {
    implementation 'com.affect.sdk:affect-sdk:0.3.0'
}
```

#### 方式三：本地Maven集成
```gradle
repositories {
    mavenLocal()
}

dependencies {
    implementation 'com.affect.sdk:affect-sdk:0.3.0'
}
```

### 2. 权限配置

在 `AndroidManifest.xml` 中添加必要的权限：

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.RECORD_AUDIO" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />

<uses-feature android:name="android.hardware.camera" android:required="false" />
<uses-feature android:name="android.hardware.camera.autofocus" android:required="false" />
```

### 3. ProGuard配置

如果使用ProGuard，在 `proguard-rules.pro` 中添加：

```proguard
# Affect SDK
-keep class com.affect.sdk.** { *; }
-keep interface com.affect.sdk.** { *; }

# OkHttp
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }

# Moshi
-keep class com.squareup.moshi.** { *; }
-keep @com.squareup.moshi.JsonClass class * {
    @com.squareup.moshi.JsonField <fields>;
}
```

## 基础使用

### 1. 初始化SDK

```java
import com.affect.sdk.core.AffectSDK;
import com.affect.sdk.core.Config;
import com.affect.sdk.core.AuthProvider;

// 创建配置
Config config = new Config.Builder()
    .apiBaseUrl("https://api.affect.com")
    .connectTimeout(30)
    .readTimeout(30)
    .writeTimeout(30)
    .enableMetrics(true)
    .build();

// 创建认证提供者
AuthProvider authProvider = new AuthProvider() {
    @Override
    public String getAccessToken() {
        return "your-access-token";
    }
    
    @Override
    public String getRefreshToken() {
        return "your-refresh-token";
    }
    
    @Override
    public void refreshToken(Callback<String> callback) {
        // 刷新token逻辑
        callback.onSuccess("new-access-token");
    }
};

// 初始化SDK
AffectSDK sdk = new AffectSDK.Builder()
    .config(config)
    .authProvider(authProvider)
    .build();
```

### 2. 图片情绪识别

```java
import com.affect.sdk.features.ImageEmotion;
import com.affect.sdk.contracts.EmotionResult;
import android.graphics.Bitmap;

// 从文件加载图片
Bitmap bitmap = BitmapFactory.decodeFile("path/to/image.jpg");

// 进行情绪识别
Result<EmotionResult, AffectError> result = ImageEmotion.analyze(
    sdk, 
    bitmap, 
    ImageCompressLevel.L1_256  // 压缩级别
);

if (result.isSuccess()) {
    EmotionResult emotion = result.getData();
    Log.d("AffectSDK", "情绪结果: " + emotion.getPrimaryEmotion());
    Log.d("AffectSDK", "置信度: " + emotion.getConfidence());
} else {
    AffectError error = result.getError();
    Log.e("AffectSDK", "识别失败: " + error.getMessage());
}
```

### 3. 文本情绪识别

```java
import com.affect.sdk.features.TextEmotion;

String text = "我今天很开心！";

Result<EmotionResult, AffectError> result = TextEmotion.analyze(sdk, text);

if (result.isSuccess()) {
    EmotionResult emotion = result.getData();
    Log.d("AffectSDK", "文本情绪: " + emotion.getPrimaryEmotion());
}
```

### 4. 音频情绪识别

```java
import com.affect.sdk.features.AudioEmotion;
import java.io.File;

File audioFile = new File("path/to/audio.wav");

Result<EmotionResult, AffectError> result = AudioEmotion.analyze(
    sdk, 
    audioFile, 
    AudioCompressLevel.L2_64K  // 压缩级别
);

if (result.isSuccess()) {
    EmotionResult emotion = result.getData();
    Log.d("AffectSDK", "音频情绪: " + emotion.getPrimaryEmotion());
}
```

### 5. 视频情绪识别

```java
import com.affect.sdk.features.VideoEmotion;
import java.io.File;

File videoFile = new File("path/to/video.mp4");

Result<EmotionResult, AffectError> result = VideoEmotion.analyze(
    sdk, 
    videoFile, 
    VideoCompressLevel.L2_720P,  // 压缩级别
    5  // 采样帧数
);

if (result.isSuccess()) {
    EmotionResult emotion = result.getData();
    Log.d("AffectSDK", "视频情绪: " + emotion.getPrimaryEmotion());
}
```

## 实时流式识别

### 1. 音频流识别

```java
import com.affect.sdk.stream.SessionManager;
import com.affect.sdk.stream.AudioStreamSession;
import com.affect.sdk.stream.VadConfig;

// 创建会话管理器
SessionManager sessionManager = sdk.getSessionManager();

// 配置VAD（语音活动检测）
VadConfig vadConfig = new VadConfig.Builder()
    .enableVad(true)
    .silenceThreshold(0.02f)
    .minSpeechDuration(200)
    .build();

// 创建音频流会话
AudioStreamSession audioSession = sessionManager.createAudioStreamSession(
    16000,     // 采样率
    100,       // 分片时长(ms)
    vadConfig  // VAD配置
);

// 设置监听器
audioSession.setListener(new AudioStreamSession.Listener() {
    @Override
    public void onConnected() {
        Log.d("AffectSDK", "音频流已连接");
    }
    
    @Override
    public void onEmotionResult(StreamEmotionResult result) {
        Log.d("AffectSDK", "实时情绪: " + result.getPrimaryEmotion());
    }
    
    @Override
    public void onError(AffectError error) {
        Log.e("AffectSDK", "流式识别错误: " + error.getMessage());
    }
    
    @Override
    public void onDisconnected() {
        Log.d("AffectSDK", "音频流已断开");
    }
});

// 开始识别
audioSession.start();

// 发送音频数据
byte[] audioData = captureAudioData();
audioSession.sendAudioData(audioData);

// 结束识别
audioSession.stop();
```

### 2. 视频流识别

```java
import com.affect.sdk.stream.VideoStreamSession;
import com.affect.sdk.stream.RateController;

// 创建帧率控制器
RateController rateController = new RateController.Builder()
    .targetFps(5)
    .adaptive(true)
    .build();

// 创建视频流会话
VideoStreamSession videoSession = sessionManager.createVideoStreamSession(
    640,           // 宽度
    480,           // 高度
    rateController // 帧率控制器
);

// 设置监听器
videoSession.setListener(new VideoStreamSession.Listener() {
    @Override
    public void onConnected() {
        Log.d("AffectSDK", "视频流已连接");
    }
    
    @Override
    public void onEmotionResult(StreamEmotionResult result) {
        Log.d("AffectSDK", "实时视频情绪: " + result.getPrimaryEmotion());
    }
    
    @Override
    public void onError(AffectError error) {
        Log.e("AffectSDK", "视频流错误: " + error.getMessage());
    }
});

// 开始识别
videoSession.start();

// 发送视频帧
Bitmap videoFrame = captureVideoFrame();
videoSession.sendVideoFrame(videoFrame);

// 结束识别
videoSession.stop();
```

## 高级配置

### 1. 网络适配

```java
Config config = new Config.Builder()
    .apiBaseUrl("https://api.affect.com")
    .connectTimeout(30)
    .readTimeout(60)  // 大文件上传需要更长时间
    .writeTimeout(60)
    .retryCount(3)
    .retryDelay(1000)
    .build();
```

### 2. 压缩级别

```java
// 图片压缩
ImageCompressLevel.L0_ORIGINAL  // 原图
ImageCompressLevel.L1_256       // 256x256
ImageCompressLevel.L2_512       // 512x512
ImageCompressLevel.L3_1024      // 1024x1024

// 音频压缩
AudioCompressLevel.L0_ORIGINAL  // 原音频
AudioCompressLevel.L1_128K      // 128Kbps
AudioCompressLevel.L2_64K       // 64Kbps
AudioCompressLevel.L3_32K       // 32Kbps

// 视频压缩
VideoCompressLevel.L0_ORIGINAL  // 原视频
VideoCompressLevel.L1_1080P     // 1080p
VideoCompressLevel.L2_720P      // 720p
VideoCompressLevel.L3_480P      // 480p
```

### 3. 错误处理

```java
Result<EmotionResult, AffectError> result = ImageEmotion.analyze(sdk, bitmap);

if (result.isSuccess()) {
    // 处理成功结果
    EmotionResult emotion = result.getData();
} else {
    // 处理错误
    AffectError error = result.getError();
    
    switch (error.getCode()) {
        case NETWORK_ERROR:
            // 网络错误
            break;
        case AUTH_ERROR:
            // 认证错误
            break;
        case SERVER_ERROR:
            // 服务器错误
            break;
        case CLIENT_ERROR:
            // 客户端错误
            break;
        case TIMEOUT_ERROR:
            // 超时错误
            break;
        default:
            // 其他错误
            break;
    }
}
```

## 最佳实践

### 1. 生命周期管理

```java
public class MainActivity extends AppCompatActivity {
    private AffectSDK sdk;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        // 初始化SDK
        sdk = new AffectSDK.Builder()
            .config(config)
            .authProvider(authProvider)
            .build();
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        // 释放资源
        if (sdk != null) {
            sdk.shutdown();
        }
    }
}
```

### 2. 异步处理

```java
// 使用异步任务避免阻塞主线程
new AsyncTask<Void, Void, Result<EmotionResult, AffectError>>() {
    @Override
    protected Result<EmotionResult, AffectError> doInBackground(Void... voids) {
        return ImageEmotion.analyze(sdk, bitmap);
    }
    
    @Override
    protected void onPostExecute(Result<EmotionResult, AffectError> result) {
        if (result.isSuccess()) {
            EmotionResult emotion = result.getData();
            updateUI(emotion);
        }
    }
}.execute();
```

### 3. 缓存策略

```java
// 实现简单的结果缓存
public class EmotionCache {
    private final LruCache<String, EmotionResult> cache;
    
    public EmotionCache() {
        cache = new LruCache<>(100);
    }
    
    public EmotionResult get(String key) {
        return cache.get(key);
    }
    
    public void put(String key, EmotionResult result) {
        cache.put(key, result);
    }
}
```

## 故障排除

### 1. 网络连接失败
- 检查网络权限
- 验证API地址
- 检查防火墙设置

### 2. 认证失败
- 验证access token
- 检查token过期时间
- 实现token刷新机制

### 3. 识别超时
- 调整超时时间
- 降低压缩级别
- 检查文件大小

### 4. 内存不足
- 优化图片尺寸
- 及时释放资源
- 使用适当的压缩级别

## 示例代码

完整的示例应用请参考 `sample-app` 模块，包含：
- 基础识别功能
- 实时流式识别
- 相机集成
- 权限处理
- UI界面

## 支持

如有问题，请联系：
- 邮箱：support@affect.com
- 文档：https://github.com/affect/sdk/docs
- Issues：https://github.com/affect/sdk/issues