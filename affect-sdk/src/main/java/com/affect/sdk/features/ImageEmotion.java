package com.affect.sdk.features;

import android.graphics.Bitmap;
import android.util.Log;

import com.affect.sdk.contracts.AffectError;
import com.affect.sdk.contracts.EmotionResult;
import com.affect.sdk.contracts.ImageCompressLevel;
import com.affect.sdk.contracts.Result;
import com.affect.sdk.core.AffectSDK;
import com.affect.sdk.core.Error;
import com.affect.sdk.media.ImagePipeline;
import com.affect.sdk.utils.Constants;
import com.affect.sdk.utils.Json;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/**
 * 图像情感识别接口类
 * * 【接口请求格式说明】
 * 采用标准 HTTP Multipart/form-data 格式，报文结构如下：
 * -----------------------------------------------------------
 * POST /api/v1/emotion/image HTTP/1.1
 * Content-Type: multipart/form-data; boundary=AndroidBoundary[时间戳]
 * * --AndroidBoundary[时间戳]
 * Content-Disposition: form-data; name="file"; filename="image.jpg"
 * Content-Type: image/jpeg
 * * [图片文件二进制数据流]
 * --AndroidBoundary[时间戳]--
 * -----------------------------------------------------------
 */
public class ImageEmotion {
    private static final String TAG = "ImageEmotion";
    // 接口完整地址，由基础配置拼接得到
    private static final String API_PATH = Constants.BASE_URL + Constants.PATH_IMAGE;
    // 单次请求图片大小阈值限制
    private static final int MAX_IMAGE_SIZE = 1024 * 1024 * 5; // 5MB

    /**
     * 核心分析方法：执行图片上传与情感分析
     */
    public static Result<EmotionResult, AffectError> analyze(AffectSDK sdk, Bitmap bitmap, ImageCompressLevel level) {
        Log.d(TAG, ">>> analyze() entered");
        if (bitmap == null) {
            return Result.error(new AffectError(Error.INVALID_PARAMETER, "Bitmap cannot be null"));
        }

        try {
            Log.d(TAG, "Analyzing image with compress level: " + level);

            // 图片预处理:尺寸缩放：根据 level 减小分辨率，防止图片太大传不动;编码压缩：将 Bitmap 转换为 JPEG 格式。
            // 最后得到的 imageData 就是一串二进制数据，就像你电脑里的 .jpg 文件内容。
            ImagePipeline pipeline = new ImagePipeline(level, sdk.getConfig());
            byte[] imageData = pipeline.process(bitmap);

            if (imageData.length > MAX_IMAGE_SIZE) {
                return Result.error(new AffectError(Error.INVALID_PARAMETER,
                        "Image too large (max " + MAX_IMAGE_SIZE + " bytes)"));
            }

            // 初始化网络请求
            String urlStr = API_PATH.trim();
            Log.d(TAG, ">>> real url = " + urlStr);

            HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("POST");

            // 构建 Multipart 协议头
            // 生成唯一的边界字符串 (Boundary)，用于分隔表单中的不同部分
            String boundary = "AndroidBoundary" + System.currentTimeMillis();
            // 关键：Content-Type 必须指定为 multipart/form-data 并带上 boundary
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            conn.setDoOutput(true);
            conn.setUseCaches(false);

            // 封装协议体并发送二进制数据
            // 使用 DataOutputStream 确保能以字节形式原样写入图片数据
            DataOutputStream dos = new DataOutputStream(conn.getOutputStream());

            // 写入起始边界及文件描述头
            // 直接把刚才压缩好的“图片肉身”塞进这个集装箱里,没有任何编码转换，保证了每一位数据在服务器端都能还原成图片
            dos.writeBytes("--" + boundary + "\r\n");
            dos.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"image.jpg\"\r\n");
            dos.writeBytes("Content-Type: image/jpeg\r\n\r\n");

            // 写入图片真实的二进制字节数组
            dos.write(imageData);

            // 写入每部分的换行符
            dos.writeBytes("\r\n");

            // 写入结束边界，标志整个表单结束
            dos.writeBytes("--" + boundary + "--\r\n");
            dos.flush();

            // 处理服务器响应
            int code = conn.getResponseCode();
            Log.d(TAG, ">>> http code = " + code);

            if (code == 200) {
                // 响应成功：读取返回的 JSON 字符串
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream()))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                    String jsonResponse = sb.toString();
                    Log.d(TAG, ">>> raw json = " + jsonResponse);

                    // 解析 JSON 并封装成 EmotionResult
                    return Result.success(parseEmotionResult(jsonResponse));
                }
            } else {
                // 处理 HTTP 状态码非 200 的异常情况
                String msg = "HTTP " + code + " " + conn.getResponseMessage();
                Log.e(TAG, ">>> http error = " + msg);
                return Result.error(new AffectError(Error.NETWORK_ERROR, msg));
            }
        } catch (Exception e) {
            // 记录异常堆栈，用于网络超时或连接失败的排查
            Log.e(TAG, ">>> http crash", e);
            return Result.error(new AffectError(Error.NETWORK_ERROR, e.getMessage(), e));
        }
    }

    /**
     * 响应解析逻辑：将后端 JSON 映射为客户端结果对象
     * 后端返回格式参考：{"label": "...", "scores": {...}, "reason": "...", "trace_id": "..."}
     */
    private static EmotionResult parseEmotionResult(String json) {
        try {
            Map<String, Object> data = Json.fromJson(json, Map.class);
            long timestamp = System.currentTimeMillis();
            String mode = "image";
            // 提取主要情感标签
            String label = (String) data.getOrDefault("label", "Unknown");
            // 提取各情感维度的评分字典
            Map<String, Float> scores = (Map<String, Float>) data.getOrDefault("scores", new HashMap<>());
            // 提取可选的业务字段
            String reason = (String) data.get("reason");
            String traceId = (String) data.getOrDefault("trace_id", "");

            return new EmotionResult(timestamp, mode, label, scores, reason, traceId);
        } catch (Exception e) {
            Log.e(TAG, "Failed to parse emotion result", e);
            return new EmotionResult(
                    System.currentTimeMillis(),
                    "image",
                    "Unknown",
                    new HashMap<>(),
                    "Parse error: " + e.getMessage(),
                    ""
            );
        }
    }
}