package com.affect.sdk.features;

import android.os.Build;
import android.util.Log;
import android.util.Size;

import com.affect.sdk.contracts.AffectError;
import com.affect.sdk.contracts.EmotionResult;
import com.affect.sdk.contracts.Result;
import com.affect.sdk.core.AffectSDK;
import com.affect.sdk.core.Error;
import com.affect.sdk.utils.Constants;
import com.affect.sdk.utils.Json;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/**
 * 本地视频情感识别处理类
 * * 【接口请求格式说明】
 * 采用标准 HTTP Multipart/form-data 格式，报文结构如下：
 * -----------------------------------------------------------
 * POST /api/v1/emotion/video/local HTTP/1.1
 * Content-Type: multipart/form-data; boundary=*****[随机时间戳]*****
 * Connection: Keep-Alive
 * * --*****[随机时间戳]*****
 * Content-Disposition: form-data; name="file"; filename="demo.mp4"
 * Content-Type: video/mp4
 * * [视频文件二进制数据流 - 代码中采用 4KB 分块流式写入]
 * * --*****[随机时间戳]*****--
 * -----------------------------------------------------------
 * 该类负责将本地存储的视频文件通过 HTTP Multipart 协议上传至后端。
 * 相比音频和图片，视频文件通常较大，因此采用了流式分块读取的方式以节省内存。
 */
public class VideoEmotionLocal {
    private static final String TAG = "VideoEmotionLocal";

    // 1. 接口路径：指向后端视频分析 API (对应后端处理路由)
    private static final String API_PATH = Constants.BASE_URL + Constants.PATH_VIDEO_LOCAL;

    // 限制视频文件最大为 100MB，防止长时间占用带宽或导致服务器超时
    private static final long MAX_FILE_SIZE = 100 * 1024 * 1024; // 最大文件大小100MB


    /**
     * 辅助方法：读取服务器响应流
     * 同时兼容处理正常流 (InputStream) 和错误流 (ErrorStream)
     */
    private static String readResponse(HttpURLConnection conn) throws Exception {
        BufferedReader reader = null;
        try {
            // 优先尝试读取 HTTP 200 状态下的正常返回内容
            reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
        } catch (Exception e) {
            // 如果发生错误（如 400, 500），则读取错误流中的详细报错 JSON
            reader = new BufferedReader(new InputStreamReader(conn.getErrorStream()));
        }

        if (reader == null) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            sb.append(line);
        }
        reader.close();
        return sb.toString();
    }

    /**
     * 对本地视频文件进行情感分析的核心方法。
     * @param sdk AffectSDK 实例
     * @param videoFile 本地视频文件路径
     * @param maxResolution 期望处理的最大分辨率（预留参数）
     * @return 情感分析结果 Result 封装
     */
    public static Result<EmotionResult, AffectError> analyze(AffectSDK sdk, File videoFile, Size maxResolution) {
        // -------------------- 1. 参数验证 --------------------
        if (videoFile == null || !videoFile.exists()) {
            AffectError error = new AffectError(Error.INVALID_PARAMETER, "Video file does not exist");
            return Result.error(error);
        }

        if (videoFile.length() > MAX_FILE_SIZE) {
            AffectError error = new AffectError(Error.INVALID_PARAMETER,
                    "Video file too large (max " + (MAX_FILE_SIZE / (1024 * 1024)) + " MB)");
            return Result.error(error);
        }

        try {
            // -------------------- 2. 初始化网络请求 (Multipart 协议) --------------------
            String lineEnd = "\r\n";
            String twoHyphens = "--";
            // 生成随机的 Boundary 字符串，用于分隔表单数据块
            String boundary = "*****" + Long.toHexString(System.currentTimeMillis()) + "*****";

            URL url = new URL(API_PATH);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setDoInput(true);
            conn.setDoOutput(true);
            conn.setUseCaches(false);
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Connection", "Keep-Alive");
            conn.setRequestProperty("Cache-Control", "no-cache");
            // 必须声明 Content-Type 为 multipart/form-data 并指定 boundary
            conn.setRequestProperty("Content-Type", "multipart/form-data;boundary=" + boundary);

            // -------------------- 3. 构建并发送协议体数据 --------------------
            DataOutputStream outputStream = new DataOutputStream(conn.getOutputStream());

            // 写入文件部分的表单头 (Header)
            // 💥 注意：name="file" 必须与后端 FastAPI/Flask 接收文件的参数名完全一致
            outputStream.writeBytes(twoHyphens + boundary + lineEnd);
            outputStream.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"" + videoFile.getName() + "\"" + lineEnd);
            outputStream.writeBytes("Content-Type: video/mp4" + lineEnd);
            outputStream.writeBytes(lineEnd); // 协议要求的空行，之后开始写入二进制内容

            // -------------------- 4. 流式写入文件内容 (避免 OOM) --------------------
            // 使用 FileInputStream 分块读取视频文件（每次 4KB）并原样写入输出流
            FileInputStream fileInputStream = new FileInputStream(videoFile);
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = fileInputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }
            fileInputStream.close();

            // 写入结束边界线，告知服务器传输完成
            outputStream.writeBytes(lineEnd);
            outputStream.writeBytes(twoHyphens + boundary + twoHyphens + lineEnd);
            outputStream.flush();
            outputStream.close();

            // -------------------- 5. 获取响应结果 --------------------
            int responseCode = conn.getResponseCode();

            if (responseCode == HttpURLConnection.HTTP_OK) {
                // HTTP 200: 读取返回的 JSON 字符串
                String jsonResponse = readResponse(conn);
                // 将 JSON 解析为客户端对象
                EmotionResult result = parseEmotionResult(jsonResponse);

                Log.d(TAG, "Video analysis completed: " + result);
                return Result.success(result);
            } else {
                // 非 200 错误：记录状态码并读取服务器返回的错误描述
                String msg = "HTTP " + responseCode + " " + conn.getResponseCode() + ". Response: " + readResponse(conn);
                Log.e(TAG, ">>> http error = " + msg);
                return Result.error(new AffectError(Error.NETWORK_ERROR, msg));
            }

        } catch (Exception e) {
            // 捕获网络异常、IO 读写异常或 URL 错误
            Log.e(TAG, "Video file upload failed (HttpURLConnection crash)", e);
            AffectError error = new AffectError(Error.NETWORK_ERROR, "Failed to upload video file: " + e.getMessage(), e);
            return Result.error(error);
        }
    }

    /**
     * 辅助方法：手动上传逻辑（备用，与 analyze 逻辑类似，封装程度更高）
     */
    private static Result<EmotionResult, AffectError> uploadVideoFile(AffectSDK sdk, File videoFile) {
        try {
            Log.d(TAG, "Uploading video file: " + videoFile.getAbsolutePath());

            // 准备上传数据 Map，Key 为后端约定的字段名 "file"
            Map<String, Object> parts = new HashMap<>();
            parts.put("file", videoFile);

            // 调用 SDK 内部的传输管理器进行 Multipart 发送
            Result<String, AffectError> response = sdk.getTransportManager().postMultipart(API_PATH, parts);

            if (response.isError()) {
                return Result.error(response.getError());
            }

            String jsonResponse = response.getValue();
            return Result.success(parseEmotionResult(jsonResponse));

        } catch (Exception e) {
            Log.e(TAG, "Video file upload failed", e);
            AffectError error = new AffectError(Error.NETWORK_ERROR, "Failed to upload video file", e);
            return Result.error(error);
        }
    }

    /**
     * 辅助方法：解析结果 JSON
     * 后端返回格式参考：{"label": "...", "scores": {...}, "reason": "...", "trace_id": "..."}
     */
    private static EmotionResult parseEmotionResult(String json) {
        try {
            Map<String, Object> data = Json.fromJson(json, Map.class);

            long timestamp = System.currentTimeMillis();
            String mode = "video_local";
            String label = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                label = (String) data.getOrDefault("label", "Unknown");
            }
            Map<String, Float> scores = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                scores = (Map<String, Float>) data.getOrDefault("scores", new HashMap<>());
            }
            String reason = (String) data.get("reason");
            String traceId = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                traceId = (String) data.getOrDefault("trace_id", "");
            }

            return new EmotionResult(timestamp, mode, label, scores, reason, traceId);

        } catch (Exception e) {
            Log.e(TAG, "Failed to parse emotion result", e);
            // 解析失败时的兜底逻辑，返回 Unknown 状态
            return new EmotionResult(
                    System.currentTimeMillis(),
                    "video_local",
                    "Unknown",
                    new HashMap<>(),
                    "Parse error: " + e.getMessage(),
                    ""
            );
        }
    }
}