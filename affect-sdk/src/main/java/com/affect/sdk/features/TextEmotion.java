package com.affect.sdk.features;

import android.util.Log;
import com.affect.sdk.contracts.AffectError;
import com.affect.sdk.contracts.EmotionResult;
import com.affect.sdk.contracts.Result;
import com.affect.sdk.core.AffectSDK;
import com.affect.sdk.core.Error;
import com.affect.sdk.utils.Constants;
import com.affect.sdk.utils.Json;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 文本情感识别处理类
 * 负责通过 HTTP POST 请求将文本发送至后端 BERT 模型进行分析
 * {"text": "实际内容"}
 */
public class TextEmotion {
    private static final String TAG = "TextEmotion";

    // 接口请求完整路径：由基础 URL 与文本分析路径拼接而成
    private static final String API_PATH = Constants.BASE_URL + Constants.PATH_TEXT;

    // 设定的最大文本长度限制
    private static final int MAX_TEXT_LENGTH = 4000;

    /**
     * 执行文本分析的核心静态方法
     * @param sdk AffectSDK 配置实例
     * @param text 用户输入的待分析文本
     * @return 返回包含结果或错误信息的 Result 对象
     */
    public static Result<EmotionResult, AffectError> analyze(AffectSDK sdk, String text) {
        Log.d(TAG, ">>> analyze() entered");

        // 1. 基本参数校验：确保文本非空且长度在允许范围内
        if (text == null || text.trim().isEmpty()) {
            return Result.error(new AffectError(Error.INVALID_PARAMETER, "Text cannot be null or empty"));
        }
        if (text.length() > MAX_TEXT_LENGTH) {
            return Result.error(new AffectError(Error.INVALID_PARAMETER,
                    "Text too long (max " + MAX_TEXT_LENGTH + " characters)"));
        }

        try {
            Log.d(TAG, "Analyzing text: " + text.substring(0, Math.min(50, text.length())) + "...");

            // 2. 数据封装：将文本放入 Map 并转换为符合后端 TextIn 结构的 JSON
            // 后端 Python 接收格式为: {"text": "实际内容"}
            Map<String, String> requestData = new HashMap<>();
            requestData.put("text", text);
            String jsonBody = Json.toJson(requestData);

            // 3. 网络连接初始化：去掉 URL 末尾可能存在的空格
            String urlStr = API_PATH.trim();
            Log.d(TAG, ">>> real url = " + urlStr);

            HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("POST"); // 采用 POST 方法请求

            // 4. 设置请求头：告知后端发送的是 UTF-8 编码的 JSON 数据
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setDoOutput(true); // 允许输出数据流

            // 5. 数据发送：将 JSON Body 写入输出流
            try (OutputStream os = conn.getOutputStream()) {
                os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            }

            // 6. 响应处理：获取 HTTP 状态码
            int code = conn.getResponseCode();
            Log.d(TAG, ">>> http code = " + code);

            if (code == 200) {
                // 请求成功（HTTP 200），读取后端返回的 JSON 结果
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                    String jsonResponse = sb.toString();

                    Log.d(TAG, ">>> raw json = " + jsonResponse);

                    // 7. 解析结果：调用私有方法解析 JSON
                    return Result.success(parseEmotionResult(jsonResponse));
                }
            } else {
                // 处理非 200 的 HTTP 错误（如 404, 500 等）
                String msg = "HTTP " + code + " " + conn.getResponseMessage();
                Log.e(TAG, ">>> http error = " + msg);
                return Result.error(new AffectError(Error.NETWORK_ERROR, msg));
            }
        } catch (Exception e) {
            // 捕获网络、超时或 IO 等异常并打印堆栈
            Log.e(TAG, ">>> http crash", e);
            return Result.error(new AffectError(Error.NETWORK_ERROR, e.getMessage(), e));
        }
    }

    /**
     * 结果解析：将后端 JSON 映射为客户端的 EmotionResult 对象
     * 后端返回格式参考：{"label": "...", "scores": {...}, "reason": "...", "trace_id": "..."}
     */
    private static EmotionResult parseEmotionResult(String json) {
        try {
            // 将 JSON 字符串解析为通用的 Map 结构
            Map<String, Object> data = Json.fromJson(json, Map.class);
            long timestamp = System.currentTimeMillis();
            String mode = "text";

            // 提取最高概率的情感标签
            String label = (String) data.getOrDefault("label", "Unknown");

            // 提取所有情感的置信度得分 Map
            Map<String, Float> scores = (Map<String, Float>) data.getOrDefault("scores", new HashMap<>());

            // 提取服务端返回的执行原因及追踪 ID
            String reason = (String) data.get("reason");
            String traceId = (String) data.getOrDefault("trace_id", "");

            return new EmotionResult(timestamp, mode, label, scores, reason, traceId);
        } catch (Exception e) {
            // 解析失败时的兜底逻辑，返回 Unknown 状态
            Log.e(TAG, "Failed to parse emotion result", e);
            return new EmotionResult(
                    System.currentTimeMillis(),
                    "text",
                    "Unknown",
                    new HashMap<>(),
                    "Parse error: " + e.getMessage(),
                    ""
            );
        }
    }
}