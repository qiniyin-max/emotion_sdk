# Android Emotion SDK 构建指南

## 环境要求

### 1. Java环境
- **JDK版本**: JDK 8 或 JDK 11 (推荐)
- **环境变量**: 确保JAVA_HOME正确配置

### macOS Java安装
```bash
# 使用Homebrew安装OpenJDK 11
brew install openjdk@11

# 配置环境变量
echo 'export PATH="/opt/homebrew/opt/openjdk@11/bin:$PATH"' >> ~/.zshrc
echo 'export JAVA_HOME="/opt/homebrew/opt/openjdk@11"' >> ~/.zshrc
source ~/.zshrc

# 验证安装
java -version
javac -version
```

### 2. Android环境
- **Android SDK**: API Level 21-34
- **Android Studio**: 最新稳定版
- **NDK**: 可选，用于原生代码优化

## 构建步骤

### 1. 克隆项目
```bash
git clone <repository-url>
cd emotion_sdk
```

### 2. 检查环境
```bash
# 检查Java
java -version

# 检查Android SDK
echo $ANDROID_HOME
ls $ANDROID_HOME/platforms
```

### 3. 构建SDK库
```bash
# 构建AAR包
./gradlew :affect-sdk:assembleRelease

# 运行测试
./gradlew :affect-sdk:test

# 生成文档
./gradlew :affect-sdk:dokkaHtml
```

### 4. 构建示例应用
```bash
# 构建APK
./gradlew :sample-app:assembleDebug

# 安装到设备
./gradlew :sample-app:installDebug
```

### 5. 发布到Maven
```bash
# 发布到本地Maven仓库
./gradlew :affect-sdk:publishToMavenLocal

# 发布到远程仓库（需要配置）
./gradlew :affect-sdk:publish
```

## 输出文件

### AAR包
- 路径: `affect-sdk/build/outputs/aar/`
- 文件: `affect-sdk-release.aar`

### 文档
- HTML文档: `affect-sdk/build/docs/`
- Javadoc: `affect-sdk/build/docs/javadoc/`

### 示例应用
- APK: `sample-app/build/outputs/apk/debug/`
- 文件: `sample-app-debug.apk`

## 集成使用

### 1. 本地集成
```gradle
dependencies {
    implementation files('path/to/affect-sdk-release.aar')
}
```

### 2. Maven集成
```gradle
dependencies {
    implementation 'com.affect.sdk:affect-sdk:0.3.0'
}
```

## 常见问题

### 1. Java版本问题
**错误**: `Unable to locate a Java Runtime`
**解决**: 安装并配置JAVA_HOME环境变量

### 2. 内存不足
**错误**: `OutOfMemoryError`
**解决**: 在gradle.properties中添加:
```properties
org.gradle.jvmargs=-Xmx2048m -XX:MaxPermSize=512m
```

### 3. 网络问题
**错误**: `Could not resolve dependencies`
**解决**: 检查网络连接，配置代理（如需要）

### 4. Android SDK问题
**错误**: `Android SDK not found`
**解决**: 确保ANDROID_HOME环境变量正确设置

## 构建脚本

项目包含以下实用脚本:
- `build_guide.sh`: 构建环境检查脚本
- `gradlew`: Gradle包装器（Unix/Linux/macOS）
- `gradlew.bat`: Gradle包装器（Windows）

## 版本信息

- **SDK版本**: 0.3.0
- **最低API**: 21 (Android 5.0)
- **目标API**: 34 (Android 14)
- **编译SDK**: 34

## 依赖库版本

- OkHttp: 4.11.0
- Moshi: 1.15.0
- CameraX: 1.3.0
- AndroidX: 最新稳定版