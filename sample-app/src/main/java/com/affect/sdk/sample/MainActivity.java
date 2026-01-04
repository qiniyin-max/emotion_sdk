package com.affect.sdk.sample;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.util.Size;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.affect.sdk.contracts.AffectError;
import com.affect.sdk.contracts.EmotionResult;
import com.affect.sdk.contracts.ImageCompressLevel;
import com.affect.sdk.contracts.Result;
import com.affect.sdk.core.AffectSDK;
import com.affect.sdk.core.TokenAuthProvider;
import com.affect.sdk.features.AudioEmotionLocal;
import com.affect.sdk.features.ImageEmotion;
import com.affect.sdk.features.StreamEmotion;
import com.affect.sdk.features.TextEmotion;
import com.affect.sdk.features.VideoEmotionLocal;
import com.affect.sdk.media.VadConfig;
import com.affect.sdk.stream.SessionManager;
import com.affect.sdk.stream.SessionManager.AudioStreamSession;
import com.affect.sdk.utils.Constants;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import nl.dionsegijn.konfetti.models.Shape;

public class MainActivity extends ComponentActivity {
    private static final int PICK_IMAGE_REQUEST = 200;
    private static final int PICK_VIDEO_REQUEST = 201;
    private static final int PICK_AUDIO_REQUEST = 202;
    private static final int REQUEST_VIDEO_CAPTURE = 203;
    private static final String TAG = "MainActivity";
    private static final int PERMISSION_REQUEST_CODE = 100;


    // 手动录音控制变量
    private MediaRecorder mediaRecorder;
    private File manualAudioFile; // 用于保存手动录制的音频文件
    private long recordingStartTime = 0;
    private AlertDialog currentDialog; // 用于跟踪和关闭当前弹窗
    private TextView dialogStatusText; // 用于操作对话框中的状态文本

    private final String[] REQUIRED_PERMISSIONS = new String[]{
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.READ_EXTERNAL_STORAGE
    };

    private AffectSDK affectSDK;
    private ExecutorService executorService;
    private nl.dionsegijn.konfetti.KonfettiView konfettiView;
    private Button btnAnalyzeImage;
    private Button btnAnalyzeText;
    private Button btnUploadLocalAudio;
    private Button btnStartAudioStream;
    private Button btnUploadLocalVideo;
    private Button btnStartVideoStream;
    private EditText editText;
    private TextView txtStatus;
    private TextView txtResult;

    private AudioStreamSession currentAudioSession;
    private SessionManager.VideoStreamSession currentVideoSession;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // 初始化SDK
        initSDK();

        // 初始化UI
        initUI();

        // 初始化线程池
        executorService = Executors.newCachedThreadPool();

        // 请求权限
        requestPermissions();
    }

    private void requestPermissions() {
        boolean allGranted = true;
        for (String permission : REQUIRED_PERMISSIONS) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                allGranted = false;
                break;
            }
        }

        if (!allGranted) {
            ActivityCompat.requestPermissions(this, REQUIRED_PERMISSIONS, PERMISSION_REQUEST_CODE);
        }
    }

    // 检查录音和存储权限
    private boolean checkPermissionsForRecording() {
        boolean recordGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        // 注意：只检查 RECORD_AUDIO 就够了，私有存储不需 WRITE_EXTERNAL_STORAGE
        return recordGranted;
    }

    // 处理权限请求结果
    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (checkPermissionsForRecording()) {
                Toast.makeText(this, "录音权限已授予。", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "录音权限被拒绝，无法进行音频分析。", Toast.LENGTH_LONG).show();
                updateStatus("权限被拒");
            }
        }
    }


    private void initSDK() {
        // 创建模拟的测试Bitmap
        Bitmap testBitmap = createTestBitmap();

        // 初始化SDK（使用模拟的API端点）
        affectSDK = new AffectSDK.Builder()
                .baseUrl(Constants.BASE_URL + Constants.PATH_AUDIO_LOCAL)
                .authProvider(new TokenAuthProvider("test-token"))
                .build();

        Log.d(TAG, "AffectSDK initialized");
    }

    private void initUI() {
        btnAnalyzeImage = findViewById(R.id.btnAnalyzeImage);
        btnAnalyzeText = findViewById(R.id.btnAnalyzeText);
        btnUploadLocalAudio = findViewById(R.id.btnUploadAudio);
        btnUploadLocalVideo = findViewById(R.id.btnUploadVideo);
        btnStartAudioStream = findViewById(R.id.btnStartAudioStream);
        btnStartVideoStream = findViewById(R.id.btnStartVideoStream);
        editText = findViewById(R.id.editText);
        txtStatus = findViewById(R.id.txtStatus);
        txtResult = findViewById(R.id.txtResult);

        konfettiView = findViewById(R.id.konfettiView);

        btnAnalyzeImage.setOnClickListener(v -> openImageChooser());
        btnAnalyzeText.setOnClickListener(v -> analyzeText());
        btnUploadLocalAudio.setOnClickListener(v -> openAudioChooser());
        btnStartAudioStream.setOnClickListener(v -> recordAudio());
        btnUploadLocalVideo.setOnClickListener(v -> openVideoChooser());
        btnStartVideoStream.setOnClickListener(v -> recordVideo());
    }

    // 负责权限检查和弹出对话框
    private void recordAudio() {
        //  检查权限
        if (!checkPermissionsForRecording()) {
            Toast.makeText(this, "点击事件已触发：请求权限中...", Toast.LENGTH_SHORT).show();
            requestPermissions();
            return;
        }

        showVoiceRecordingDialog();
    }

    private void recordVideo() {
        Log.d(TAG, "recordVideo: 准备调起录像机");

        // 1. 检查权限
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, PERMISSION_REQUEST_CODE);
            return;
        }

        // 2. 构造 Intent
        Intent takeVideoIntent = new Intent(MediaStore.ACTION_VIDEO_CAPTURE);
        takeVideoIntent.addCategory(Intent.CATEGORY_DEFAULT); // 显式声明分类
        takeVideoIntent.putExtra(MediaStore.EXTRA_DURATION_LIMIT, 10);
        takeVideoIntent.putExtra(MediaStore.EXTRA_VIDEO_QUALITY, 1);

        try {
            // 直接启动，不再使用 resolveActivity 判断
            startActivityForResult(takeVideoIntent, REQUEST_VIDEO_CAPTURE);
            Log.d(TAG, "recordVideo: 已执行 startActivityForResult");
        } catch (Exception e) {
            Log.e(TAG, "recordVideo: 失败", e);
            // 如果依然报错，可能是没有任何相机应用能处理该 Intent
            showError("调起相机失败，请确认系统已预装相机应用");
        }
    }

    //  使用自定义 XML 布局来显示长按录音对话框
    private void showVoiceRecordingDialog() {
        // 1. 加载自定义布局 (确保 res/layout/dialog_voice_record.xml 存在)
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_voice_record, null);

        // 2. 找到布局中的元素
        Button recordButton = dialogView.findViewById(R.id.btnRecordDialog);
        dialogStatusText = dialogView.findViewById(R.id.dialogStatusText); // 引用状态文本
        TextView dialogHintText = dialogView.findViewById(R.id.dialogHintText);

        // 3. 构建并显示对话框
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("语音情感分析");
        builder.setView(dialogView);

        currentDialog = builder.create();

        // 4. 核心逻辑：设置 OnTouchListener 来实现长按开始，松开结束
        recordButton.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN: // 按下 (长按开始)
                        if (mediaRecorder == null) {
                            startManualRecording();
                            // 录音开始后的 UI 变化
                            recordButton.setBackgroundColor(Color.parseColor("#e53e3e")); // 红色提示录音中
                            dialogHintText.setVisibility(View.VISIBLE); // 显示提示
                            dialogStatusText.setText("录音中... 请保持按压");
                        }
                        return true;
                    case MotionEvent.ACTION_UP: // 松开 (录音结束)
                        if (mediaRecorder != null) {
                            stopManualRecording();
                            // 停止录音后的 UI 变化将由 stopManualRecording 关闭对话框来处理
                        }
                        return true;
                }
                return false;
            }
        });

        currentDialog.show();
    }

    // 启动手动录音
    private void startManualRecording() {
        try {
            // 1. 设置文件路径 (使用 .mp4 格式，兼容性好)
            String fileName = getCacheDir().getAbsolutePath() + "/audio_" + System.currentTimeMillis() + ".mp4";
            manualAudioFile = new File(fileName);

            // 2. 初始化 MediaRecorder
            mediaRecorder = new MediaRecorder();
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            mediaRecorder.setAudioSamplingRate(16000);
            mediaRecorder.setOutputFile(manualAudioFile.getAbsolutePath());

            mediaRecorder.prepare();
            mediaRecorder.start(); // 录音开始
            recordingStartTime = System.currentTimeMillis();

            // 只更新对话框内的状态文本
            if (dialogStatusText != null) {
                dialogStatusText.setText("录音中... 计时开始");
            }

        } catch (Exception e) {
            if (currentDialog != null) currentDialog.dismiss();
            showError("录音启动失败: " + e.getMessage());
            Log.e(TAG, "Recording start failed", e);
            if (mediaRecorder != null) {
                mediaRecorder.release();
                mediaRecorder = null;
            }
        }
    }

    // 停止手动录音并触发分析
    private void stopManualRecording() {
        if (mediaRecorder != null) {
            try {
                mediaRecorder.stop();
                mediaRecorder.release();
                mediaRecorder = null;

                if (currentDialog != null) currentDialog.dismiss(); // 停止后关闭对话框

                // 清除对话框状态引用
                dialogStatusText = null;

                long duration = System.currentTimeMillis() - recordingStartTime;

                if (duration < 500) { // 录音太短 (例如少于 0.5 秒)
                    showError("录音时间太短 (少于0.5秒)，已取消");
                    if (manualAudioFile.exists()) manualAudioFile.delete();
                    updateStatus("就绪");
                } else {
                    // 录音有效，执行分析
                    analyzeManualAudio(manualAudioFile);
                }
            } catch (RuntimeException e) {
                // 捕获 stop() 失败的异常
                if (currentDialog != null) currentDialog.dismiss();
                showError("录音停止失败，文件可能无效: " + e.getMessage());
                if (manualAudioFile != null && manualAudioFile.exists()) manualAudioFile.delete();
                updateStatus("就绪");
            }
        }
    }

    // 用于处理手动录制的文件的分析方法
    private void analyzeManualAudio(File audioFile) {
        showResult("分析中...");
        updateStatus("上传手动录音...");

        executorService.execute(() -> {
            try {
                // 使用 AudioEmotionLocal 的逻辑进行上传和分析
                Result<EmotionResult, AffectError> result = AudioEmotionLocal.analyze(affectSDK, audioFile);

                runOnUiThread(() -> {
                    if (result.isSuccess()) {
                        EmotionResult emotion = result.getValue();
                        showResult("录音情感: " + emotion.getLabel() + "\n置信度: " + formatScores(emotion.getScores()));
                        if (konfettiView != null) konfettiView.post(this::startConfetti);
                    } else {
                        showError("录音分析失败: " + result.getError().getMessage());
                    }
                    updateStatus("就绪");
                });
            } catch (Exception e) {
                runOnUiThread(() -> showError("异常: " + e.getMessage()));
            } finally {
                // 清理录音文件
                if (audioFile != null && audioFile.exists()) audioFile.delete();
            }
        });
    }

    // 触发粒子动画的方法
    private void startConfetti() {
        if (konfettiView == null) return;

        float viewWidth = konfettiView.getWidth();
        float viewHeight = konfettiView.getHeight();

        if (viewWidth > 0 && viewHeight > 0) {
            konfettiView.build()
                    .addColors(Color.YELLOW, Color.GREEN, Color.MAGENTA)
                    .setDirection(0.0, 359.0)
                    .setSpeed(1f, 5f)
                    .setFadeOutEnabled(true)
                    .setTimeToLive(3000L)
                    .addShapes(Shape.Square.INSTANCE, Shape.Circle.INSTANCE)
                    .addSizes(new nl.dionsegijn.konfetti.models.Size(12, 5))
                    .setPosition(viewWidth / 2f, viewHeight / 2f)
                    .burst(1000);
        }
    }

    // 打开音频选择器
    private void openAudioChooser() {
        Intent intent = new Intent();
        intent.setType("audio/*");
        intent.setAction(Intent.ACTION_GET_CONTENT);
        startActivityForResult(Intent.createChooser(intent, "选择音频文件"), PICK_AUDIO_REQUEST);
    }

    // 执行音频分析 (用于本地文件选择)
    private void analyzeAudioLocal(File audioFile) {
        showResult("音频分析中...");
        updateStatus("上传音频...");

        executorService.execute(() -> {
            try {
                // AudioEmotionLocal.analyze() 使用了 Multipart 表单上传逻辑
                Result<EmotionResult, AffectError> result = AudioEmotionLocal.analyze(affectSDK, audioFile);
                runOnUiThread(() -> {
                    if (result.isSuccess()) {
                        EmotionResult emotion = result.getValue();
                        showResult("本地音频情感: " + emotion.getLabel() + "\n置信度: " + formatScores(emotion.getScores()));
                        if (konfettiView != null) konfettiView.post(this::startConfetti);
                    } else {
                        showError("音频分析失败: " + result.getError().getMessage());
                    }
                    updateStatus("就绪");
                });
            } catch (Exception e) {
                runOnUiThread(() -> showError("异常: " + e.getMessage()));
            } finally {
                if (audioFile != null && audioFile.exists()) audioFile.delete();
            }
        });
    }

    // 打开视频选择器
    private void openVideoChooser() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("video/*");
        // 强制增加类别，提高真机兼容性
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        try {
            // 使用 createChooser 弹出统一的选择界面
            startActivityForResult(Intent.createChooser(intent, "选择视频文件"), PICK_VIDEO_REQUEST);
        } catch (Exception e) {
            showError("无法打开文件选择器: " + e.getMessage());
        }
    }

    //本地视频分析方法
    private void analyzeVideoLocal(File videoFile) {
        showResult("分析中...");
        updateStatus("上传并分析本地视频中...");

        final Size maxResolution = new Size(640, 480);

        executorService.execute(() -> {
            try {
                Result<EmotionResult, AffectError> result = VideoEmotionLocal.analyze(affectSDK, videoFile, maxResolution);

                runOnUiThread(() -> {
                    if (result.isSuccess()) {
                        EmotionResult emotion = result.getValue();
                        showResult("本地视频情感: " + emotion.getLabel() +
                                "\n置信度: " + formatScores(emotion.getScores()));

                        if (konfettiView != null) {
                            konfettiView.post(this::startConfetti);
                        }
                    } else {
                        showError("本地视频分析失败: " + result.getError().getMessage());
                    }
                    updateStatus("就绪");
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    showError("本地视频分析异常: " + e.getMessage());
                    updateStatus("就绪");
                });
            } finally {
                if (videoFile != null && videoFile.exists()) {
                    videoFile.delete();
                }
            }
        });
    }

    // 打开图片选择器
    private void openImageChooser() {
        Intent intent = new Intent();
        intent.setType("image/*");
        intent.setAction(Intent.ACTION_GET_CONTENT);
        startActivityForResult(Intent.createChooser(intent, "选择图片"), PICK_IMAGE_REQUEST);
    }

    // 处理 Activity 返回结果
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode != RESULT_OK) {
            updateStatus("操作取消");
            return;
        }

        if (requestCode == PICK_IMAGE_REQUEST) {
            Uri imageUri = data.getData();
            try {
                Bitmap bitmap = getBitmapFromUri(imageUri);
                if (bitmap != null) {
                    analyzeImage(bitmap);
                } else {
                    showError("无法加载图片");
                }
            } catch (Exception e) {
                showError("图片处理失败: " + e.getMessage());
            }

        }
        else if (requestCode == REQUEST_VIDEO_CAPTURE) {
            // 注意：有些机型 data 可能为 null，但我们可以尝试从 data.getData() 获取路径
            Uri videoUri = (data != null) ? data.getData() : null;

            if (videoUri != null) {
                Log.d(TAG, "录制完成，路径: " + videoUri.toString());
                File videoFile = getVideoFileFromUri(videoUri);
                if (videoFile != null) {
                    analyzeVideoLocal(videoFile);
                }
            } else {
                showError("无法获取录制视频的数据路径");
            }
        }
        else if (requestCode == PICK_AUDIO_REQUEST) {Uri audioUri = data.getData();
            try {
                File audioFile = getAudioFileFromUri(audioUri);
                if (audioFile != null) {
                    analyzeAudioLocal(audioFile);
                } else {
                    showError("无法获取音频文件");
                }
            } catch (Exception e) {
                showError("音频处理失败: " + e.getMessage());
            }
        }
        else if (requestCode == PICK_VIDEO_REQUEST) {
            Uri videoUri = data.getData();
            try {
                File videoFile = getVideoFileFromUri(videoUri);
                if (videoFile != null) {
                    analyzeVideoLocal(videoFile);
                } else {
                    showError("无法获取视频文件");
                }
            } catch (Exception e) {
                showError("视频处理失败: " + e.getMessage());
            }
        }
    }

    // --- 辅助文件处理函数 ---
    private File getVideoFileFromUri(Uri uri) {
        try {
            String tempFileName = "temp_video_" + System.currentTimeMillis() + ".mp4";
            File tempFile = new File(getCacheDir(), tempFileName);

            try (InputStream inputStream = getContentResolver().openInputStream(uri);
                 java.io.OutputStream outputStream = new java.io.FileOutputStream(tempFile)) {
                if (inputStream == null) return null;

                byte[] buffer = new byte[4096];
                int bytesRead;
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                }
                outputStream.flush();
            }
            return tempFile;
        } catch (Exception e) {
            Log.e(TAG, "获取视频文件失败", e);
            return null;
        }
    }

    private File getAudioFileFromUri(Uri uri) {
        try {
            String tempFileName = "temp_audio_" + System.currentTimeMillis() + ".wav";
            File tempFile = new File(getCacheDir(), tempFileName);

            try (InputStream inputStream = getContentResolver().openInputStream(uri);
                 java.io.OutputStream outputStream = new java.io.FileOutputStream(tempFile)) {
                if (inputStream == null) return null;

                byte[] buffer = new byte[4096];
                int bytesRead;
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                }
                outputStream.flush();
            }
            return tempFile;
        } catch (Exception e) {
            Log.e(TAG, "获取音频文件失败", e);
            return null;
        }
    }

    private Bitmap getBitmapFromUri(Uri uri) throws FileNotFoundException {
        InputStream inputStream = getContentResolver().openInputStream(uri);
        return BitmapFactory.decodeStream(inputStream);
    }

    private Bitmap createTestBitmap() {
        int width = 256;
        int height = 256;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int red = (x * 255) / width;
                int green = (y * 255) / height;
                int blue = 128;
                paint.setColor(Color.rgb(red, green, blue));
                canvas.drawPoint(x, y, paint);
            }
        }
        return bitmap;
    }

    private void analyzeImage(Bitmap bitmap) {
        showResult("分析中...");
        updateStatus("上传并分析本地图像中...");

        executorService.execute(() -> {
            try {
                Result<EmotionResult, AffectError> result = ImageEmotion.analyze(
                        affectSDK, bitmap, ImageCompressLevel.L1_256);

                runOnUiThread(() -> {
                    if (result.isSuccess()) {
                        EmotionResult emotion = result.getValue();
                        showResult("图像情感: " + emotion.getLabel() +
                                "\n置信度: " + formatScores(emotion.getScores()));

                        if (konfettiView != null) {
                            konfettiView.post(this::startConfetti);
                        }
                    } else {
                        showError("图像分析失败: " + result.getError().getMessage());
                    }
                    updateStatus("就绪");
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    showError("图像分析异常: " + e.getMessage());
                    updateStatus("就绪");
                });
            }
        });
    }

    private void analyzeText() {
        String text = editText.getText().toString().trim();
        if (text.isEmpty()) {
            Toast.makeText(this, "请输入要分析的文本", Toast.LENGTH_SHORT).show();
            return;
        }
        showResult("分析中...");
        updateStatus("分析文本中...");

        executorService.execute(() -> {
            try {
                Result<EmotionResult, AffectError> result = TextEmotion.analyze(affectSDK, text);

                runOnUiThread(() -> {
                    if (result.isSuccess()) {
                        EmotionResult emotion = result.getValue();
                        showResult("文本情感: " + emotion.getLabel() +
                                "\n置信度: " + formatScores(emotion.getScores()));

                        if (konfettiView != null) {
                            konfettiView.post(this::startConfetti);
                        }
                    } else {
                        showError("文本分析失败: " + result.getError().getMessage());
                    }
                    updateStatus("就绪");
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    showError("文本分析异常: " + e.getMessage());
                    updateStatus("就绪");
                });
            }
        });
    }


    private void startAudioStream() {
        updateStatus("启动音频流...");

        executorService.execute(() -> {
            try {
                currentAudioSession = StreamEmotion.createAudioStream(
                        affectSDK, 16000, 1000, new VadConfig(true, 2));

                currentAudioSession.start(result -> {
                    runOnUiThread(() -> {
                        showResult("流式音频情感: " + result.getLabel() +
                                "\n置信度: " + formatScores(result.getScores()));
                    });
                });

                runOnUiThread(() -> {
                    updateStatus("音频流式传输中...");
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    showError("音频流启动失败: " + e.getMessage());
                    updateStatus("就绪");
                });
            }
        });
    }

    private void stopStream() {
        updateStatus("停止流...");

        executorService.execute(() -> {
            try {
                if (currentAudioSession != null) {
                    currentAudioSession.stop();
                    currentAudioSession = null;
                }

                if (currentVideoSession != null) {
                    currentVideoSession.stop();
                    currentVideoSession = null;
                }

                runOnUiThread(() -> {
                    updateStatus("就绪");
                    Toast.makeText(this, "流已停止", Toast.LENGTH_SHORT).show();
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    showError("停止流失败: " + e.getMessage());
                    updateStatus("就绪");
                });
            }
        });
    }

    private void updateStatus(String status) {
        txtStatus.setText(status);
    }

    private void showResult(String result) {
        txtResult.setText(result);
    }

    private void showError(String error) {
        txtResult.setText("错误: " + error);
        Toast.makeText(this, error, Toast.LENGTH_LONG).show();
    }

    private String formatScores(Map<String, Float> scores) {
        if (scores == null || scores.isEmpty()) {
            return "无数据";
        }

        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Float> entry : scores.entrySet()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(entry.getKey()).append(": ").append(String.format("%.2f", entry.getValue()));
        }
        return sb.toString();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // 确保在 Activity 销毁时释放 MediaRecorder
        if (mediaRecorder != null) {
            mediaRecorder.release();
            mediaRecorder = null;
        }

        // 停止音频会话
        if (currentAudioSession != null) {
            currentAudioSession.stop();
        }
        // 关闭线程池
        if (executorService != null) {
            executorService.shutdown();
        }
    }
}