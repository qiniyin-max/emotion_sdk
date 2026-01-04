#!/bin/bash

# Android Emotion SDK 发布脚本

set -e

echo "🚀 Android Emotion SDK 发布脚本"
echo "=================================="

# 检查Java环境
check_java() {
    if ! command -v java &> /dev/null; then
        echo "❌ Java未安装，请先安装Java"
        echo "macOS用户可以使用: brew install openjdk@11"
        exit 1
    fi
    
    JAVA_VERSION=$(java -version 2>&1 | head -n1 | cut -d'"' -f2)
    echo "✅ Java版本: $JAVA_VERSION"
}

# 检查Gradle包装器
check_gradle() {
    if [ ! -f "./gradlew" ]; then
        echo "❌ Gradle包装器不存在"
        exit 1
    fi
    echo "✅ Gradle包装器已找到"
}

# 清理构建
clean_build() {
    echo "🧹 清理构建文件..."
    ./gradlew clean
    echo "✅ 清理完成"
}

# 运行测试
run_tests() {
    echo "🧪 运行单元测试..."
    ./gradlew :affect-sdk:test
    echo "✅ 测试通过"
}

# 构建AAR包
build_aar() {
    echo "📦 构建AAR包..."
    ./gradlew :affect-sdk:assembleRelease
    echo "✅ AAR包构建完成"
}

# 生成文档
generate_docs() {
    echo "📚 生成API文档..."
    ./gradlew :affect-sdk:generateJavadoc
    echo "✅ 文档生成完成"
}

# 发布到本地Maven
publish_local() {
    echo "🏠 发布到本地Maven仓库..."
    ./gradlew :affect-sdk:publishToMavenLocal
    echo "✅ 本地发布完成"
}

# 构建示例应用
build_sample() {
    echo "📱 构建示例应用..."
    ./gradlew :sample-app:assembleDebug
    echo "✅ 示例应用构建完成"
}

# 显示结果
show_results() {
    echo ""
    echo "🎉 构建完成！"
    echo "=================="
    echo ""
    echo "📦 AAR包:"
    ls -la affect-sdk/build/outputs/aar/
    echo ""
    echo "📚 文档:"
    ls -la affect-sdk/build/docs/
    echo ""
    echo "📱 示例APK:"
    ls -la sample-app/build/outputs/apk/debug/
    echo ""
    echo "🏠 本地Maven: ~/.m2/repository/com/affect/sdk/affect-sdk/"
    echo ""
}

# 主流程
main() {
    check_java
    check_gradle
    clean_build
    run_tests
    build_aar
    generate_docs
    publish_local
    build_sample
    show_results
    
    echo "✨ 所有任务完成！SDK已准备就绪。"
}

# 运行主流程
main "$@"