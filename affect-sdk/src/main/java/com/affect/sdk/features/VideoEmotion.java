package com.affect.sdk.features;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.provider.MediaStore;
import android.util.Size;

import com.affect.sdk.contracts.AffectError;
import com.affect.sdk.contracts.EmotionResult;
import com.affect.sdk.contracts.Result;
import com.affect.sdk.core.AffectSDK;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public class VideoEmotion {
    private static final String TAG = "VideoEmotion";

    /**
     * 启动系统录像界面
     */
    public static void startRecording(Activity activity, int requestCode) {
        Intent intent = new Intent(MediaStore.ACTION_VIDEO_CAPTURE);
        if (intent.resolveActivity(activity.getPackageManager()) != null) {
            intent.putExtra(MediaStore.EXTRA_DURATION_LIMIT, 10); // 限制10秒
            intent.putExtra(MediaStore.EXTRA_VIDEO_QUALITY, 1);
            activity.startActivityForResult(intent, requestCode);
        }
    }

    /**
     * 处理录制结果并进行分析
     */
    public static void handleActivityResult(AffectSDK sdk, Intent data, Activity context, AnalysisCallback callback) {
        Uri videoUri = data.getData();
        if (videoUri == null) {
            callback.onError("无法获取视频数据");
            return;
        }

        // 异步执行分析任务
        new Thread(() -> {
            File tempFile = null;
            try {
                // 1. Uri 转临时 File
                tempFile = createTempFileFromUri(context, videoUri);
                if (tempFile == null) {
                    context.runOnUiThread(() -> callback.onError("临时文件创建失败"));
                    return;
                }

                // 2. 调用 VideoEmotionLocal 进行分析
                Result<EmotionResult, AffectError> result = VideoEmotionLocal.analyze(sdk, tempFile, new Size(640, 480));

                // 3. 回调结果
                File finalTempFile = tempFile;
                context.runOnUiThread(() -> {
                    if (result.isSuccess()) {
                        callback.onSuccess(result.getValue());
                    } else {
                        callback.onError(result.getError().getMessage());
                    }
                    // 4. 清理
                    if (finalTempFile.exists()) finalTempFile.delete();
                });

            } catch (Exception e) {
                context.runOnUiThread(() -> callback.onError("分析异常: " + e.getMessage()));
                if (tempFile != null && tempFile.exists()) tempFile.delete();
            }
        }).start();
    }

    private static File createTempFileFromUri(Activity context, Uri uri) throws Exception {
        File file = new File(context.getCacheDir(), "recorded_video_" + System.currentTimeMillis() + ".mp4");
        try (InputStream is = context.getContentResolver().openInputStream(uri);
             FileOutputStream os = new FileOutputStream(file)) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = is.read(buffer)) != -1) os.write(buffer, 0, read);
        }
        return file;
    }

    public interface AnalysisCallback {
        void onSuccess(EmotionResult result);
        void onError(String message);
    }
}