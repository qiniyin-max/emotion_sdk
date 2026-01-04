package com.affect.sdk.media;

import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.util.Log;
import com.affect.sdk.contracts.ImageCompressLevel;
import com.affect.sdk.core.Config;
import java.io.ByteArrayOutputStream;

public class ImagePipeline implements MediaPipeline<Bitmap, byte[]> {
    private static final String TAG = "ImagePipeline";

    private final ImageCompressLevel compressLevel;
    private final Config.ImageLevelConfig imageConfig;

    public ImagePipeline(ImageCompressLevel compressLevel, Config config) {
        this.compressLevel = compressLevel;
        this.imageConfig = config.getImageLevels().get(compressLevel);
        Log.d(TAG, "Initialized ImagePipeline: " + compressLevel +
                ", size=" + imageConfig.getSize().getWidth() + "x" + imageConfig.getSize().getHeight() +
                ", quality=" + imageConfig.getJpegQuality());
    }

    @Override
    public byte[] process(Bitmap input) throws Exception {
        if (input == null) {
            throw new IllegalArgumentException("Input bitmap cannot be null");
        }

        Log.d(TAG, "Processing image: " + input.getWidth() + "x" + input.getHeight() +
                ", config=" + imageConfig.getSize().getWidth() + "x" + imageConfig.getSize().getHeight() +
                ", quality=" + imageConfig.getJpegQuality());

        // 确保 Bitmap 是可压缩的格式
        Bitmap sourceBitmap;
        if (input.getConfig() == null || input.getConfig() == Bitmap.Config.RGB_565) {
            sourceBitmap = input.copy(Bitmap.Config.ARGB_8888, true);
            Log.d(TAG, "Converted bitmap to ARGB_8888 format");
        } else {
            sourceBitmap = input;
        }

        try {
            // 调整尺寸
            Bitmap resizedBitmap = resizeBitmap(sourceBitmap,
                    imageConfig.getSize().getWidth(),
                    imageConfig.getSize().getHeight());

            // 压缩为JPEG
            byte[] jpegData = compressToJpeg(resizedBitmap, imageConfig.getJpegQuality());

            // 验证 JPEG 数据是否有效
            if (!isValidJpeg(jpegData)) {
                Log.e(TAG, "生成的JPEG数据无效! 尝试使用默认质量重新压缩");
                jpegData = compressToJpeg(resizedBitmap, 85);

                if (!isValidJpeg(jpegData)) {
                    Log.e(TAG, "重新压缩后仍无效!");
                    throw new Exception("无法生成有效的JPEG图像数据");
                }
            }

            // 记录JPEG头部用于调试
            if (jpegData.length >= 4) {
                String header = String.format("%02X %02X %02X %02X",
                        jpegData[0] & 0xFF,
                        jpegData[1] & 0xFF,
                        jpegData[2] & 0xFF,
                        jpegData[3] & 0xFF);
                Log.d(TAG, "生成的JPEG头部 (hex): " + header +
                        ", 大小: " + jpegData.length + " bytes");
            }

            // 清理临时bitmap
            if (resizedBitmap != sourceBitmap && !resizedBitmap.isRecycled()) {
                resizedBitmap.recycle();
            }
            if (sourceBitmap != input && !sourceBitmap.isRecycled()) {
                sourceBitmap.recycle();
            }

            Log.d(TAG, "Image processed successfully: output size=" + jpegData.length + " bytes");
            return jpegData;

        } catch (Exception e) {
            if (sourceBitmap != input && !sourceBitmap.isRecycled()) {
                try {
                    sourceBitmap.recycle();
                } catch (Exception ex) {
                    Log.e(TAG, "Error recycling bitmap", ex);
                }
            }
            Log.e(TAG, "Failed to process image", e);
            throw new Exception("Image processing failed: " + e.getMessage(), e);
        }
    }

    private Bitmap resizeBitmap(Bitmap bitmap, int targetWidth, int targetHeight) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        Log.d(TAG, "Resizing image: " + width + "x" + height + " -> " + targetWidth + "x" + targetHeight);

        if (width == targetWidth && height == targetHeight) {
            return bitmap;
        }

        float scaleWidth = ((float) targetWidth) / width;
        float scaleHeight = ((float) targetHeight) / height;
        float scale = Math.min(scaleWidth, scaleHeight);

        if (Math.abs(scale - 1.0f) < 0.01f) {
            return bitmap;
        }

        Matrix matrix = new Matrix();
        matrix.postScale(scale, scale);

        Bitmap resized = Bitmap.createBitmap(bitmap, 0, 0, width, height, matrix, true);
        if (resized == null) {
            Log.e(TAG, "Bitmap.createBitmap returned null, using original bitmap");
            return bitmap;
        }

        return resized;
    }

    private byte[] compressToJpeg(Bitmap bitmap, int quality) {
        Log.d(TAG, "Compressing to JPEG with quality: " + quality);

        int safeQuality = Math.max(1, Math.min(100, quality));

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        boolean success = bitmap.compress(Bitmap.CompressFormat.JPEG, safeQuality, outputStream);

        if (!success) {
            Log.e(TAG, "Bitmap.compress failed!");
            outputStream.reset();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, outputStream);
        }

        return outputStream.toByteArray();
    }

    /**
     * 验证字节数组是否包含有效的 JPEG 头部
     */
    private boolean isValidJpeg(byte[] data) {
        if (data == null || data.length < 4) {
            return false;
        }

        return (data[0] & 0xFF) == 0xFF &&
                (data[1] & 0xFF) == 0xD8 &&
                (data[2] & 0xFF) == 0xFF;
    }
}
