package com.affect.sdk.features;

import android.os.Build;
import android.util.Log;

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
 * 本地音频情感识别处理类
 * * 【接口请求格式说明】
 * 采用标准 HTTP Multipart/form-data 格式，报文结构如下：
 * -----------------------------------------------------------
 * POST /api/v1/emotion/audio/local HTTP/1.1
 * Content-Type: multipart/form-data; boundary=*****[随机时间戳]*****
 * * --*****[随机时间戳]*****
 * Content-Disposition: form-data; name="file"; filename="audio.mp3"
 * Content-Type: audio/mpeg
 * * [音频文件二进制流数据]
 * --*****[随机时间戳]*****--
 * -----------------------------------------------------------
 */
public class AudioEmotionLocal {
    private static final String TAG = "AudioEmotionLocal";

    // 1. 接口路径：指向后端音频分析 API (例如 http://ip:8000/api/v1/emotion/audio)
    private static final String API_PATH = Constants.BASE_URL + Constants.PATH_AUDIO_LOCAL;

    // 限制单次上传的音频文件大小，防止内存溢出或网络超时
    private static final long MAX_FILE_SIZE = 50 * 1024 * 1024; // 音频限制50MB

    /**
     * 上传本地音频文件进行情感分析
     * @param sdk AffectSDK 实例
     * @param audioFile 指向本地录音文件的 File 对象
     */
    public static Result<EmotionResult, AffectError> analyze(AffectSDK sdk, File audioFile) {
        // -------------------- 1. 参数验证 --------------------
        if (audioFile == null || !audioFile.exists()) {
            return Result.error(new AffectError(Error.INVALID_PARAMETER, "音频文件不存在"));
        }

        if (audioFile.length() > MAX_FILE_SIZE) {
            return Result.error(new AffectError(Error.INVALID_PARAMETER, "音频文件过大 (max 50MB)"));
        }

        try {
            // -------------------- 2. 网络请求配置 (Multipart) --------------------
            // Multipart 协议要求使用分界线 (Boundary) 来区分表单中的各个部分
            String lineEnd = "\r\n";
            String twoHyphens = "--";
            String boundary = "*****" + Long.toHexString(System.currentTimeMillis()) + "*****";

            URL url = new URL(API_PATH);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setDoInput(true);
            conn.setDoOutput(true);
            conn.setUseCaches(false);
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Connection", "Keep-Alive");
            // 关键：声明上传模式为 multipart/form-data 并传递边界字符串
            conn.setRequestProperty("Content-Type", "multipart/form-data;boundary=" + boundary);

            // 使用 DataOutputStream 写入原始二进制数据
            DataOutputStream outputStream = new DataOutputStream(conn.getOutputStream());

            // -------------------- 3. 写入文件 Header --------------------
            // name="file" 对应后端接口中接收文件的参数名（例如 FastAPI 中的 file: UploadFile = File(...)）
            outputStream.writeBytes(twoHyphens + boundary + lineEnd);
            outputStream.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"" + audioFile.getName() + "\"" + lineEnd);
            // 声明音频格式，有助于后端模型选择正确的解码器
            outputStream.writeBytes("Content-Type: audio/mpeg" + lineEnd);
            outputStream.writeBytes(lineEnd);

            // -------------------- 4. 写入音频文件二进制流 --------------------
            // 将本地文件读取并原样写入到网络输出流中，不进行任何字符集转换，保证音频不损坏
            FileInputStream fileInputStream = new FileInputStream(audioFile);
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = fileInputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }
            fileInputStream.close();

            // -------------------- 5. 写入结束边界 --------------------
            // 必须以两个连字符开头并以两个连字符结尾，告知服务器数据已传输完毕
            outputStream.writeBytes(lineEnd);
            outputStream.writeBytes(twoHyphens + boundary + twoHyphens + lineEnd);
            outputStream.flush();
            outputStream.close();

            // -------------------- 6. 获取响应与解析 --------------------
            int responseCode = conn.getResponseCode();
            if (responseCode == HttpURLConnection.HTTP_OK) {
                // 读取后端返回的 JSON 结果字符串
                String jsonResponse = readResponse(conn);
                // 调用解析逻辑转换为 EmotionResult 对象
                EmotionResult result = parseEmotionResult(jsonResponse);
                Log.d(TAG, "音频分析成功: " + result.getLabel());
                return Result.success(result);
            } else {
                // 处理 4xx 或 5xx 错误
                String errorMsg = "HTTP " + responseCode + ": " + readResponse(conn);
                return Result.error(new AffectError(Error.NETWORK_ERROR, errorMsg));
            }

        } catch (Exception e) {
            // 捕获网络异常或文件 IO 错误
            Log.e(TAG, "音频上传失败", e);
            return Result.error(new AffectError(Error.NETWORK_ERROR, "异常: " + e.getMessage()));
        }
    }

    /**
     * 辅助方法：读取网络响应流，将其转换为字符串
     */
    private static String readResponse(HttpURLConnection conn) throws Exception {
        BufferedReader reader;
        try {
            reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
        } catch (Exception e) {
            // 如果请求出错，尝试从 ErrorStream 读取后端返回的报错信息
            reader = new BufferedReader(new InputStreamReader(conn.getErrorStream()));
        }
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) sb.append(line);
        reader.close();
        return sb.toString();
    }

    /**
     * 辅助方法：解析结果 JSON
     * 后端返回格式参考：{"label": "...", "scores": {...}, "reason": "...", "trace_id": "..."}
     */
    private static EmotionResult parseEmotionResult(String json) {
        try {
            Map<String, Object> data = Json.fromJson(json, Map.class);
            long timestamp = System.currentTimeMillis();
            String label = "Unknown";
            // 针对 Android 7.0 及以上版本获取字段，适配低版本
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                label = (String) data.getOrDefault("label", "Unknown");
            }
            Map<String, Float> scores = new HashMap<>();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                scores = (Map<String, Float>) data.getOrDefault("scores", new HashMap<>());
            }
            String reason = (String) data.get("reason");

            return new EmotionResult(timestamp, "audio_local", label, scores, reason, "");
        } catch (Exception e) {
            // 解析失败时的容错处理
            return new EmotionResult(System.currentTimeMillis(), "audio_local", "ParseError", new HashMap<>(), e.getMessage(), "");
        }
    }
}