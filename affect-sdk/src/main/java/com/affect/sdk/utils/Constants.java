package com.affect.sdk.utils;

public class Constants {
    // 💥 只需要在这里修改一次 IP
    public static final String BASE_URL_LOCAL = "http://10.0.2.2:";
    public static final String BASE_URL_PHONE = "http://192.168.43.64:";
    public static final String BASE_URL = BASE_URL_LOCAL;
    // 各个功能模块的具体路径后缀
    public static final String PATH_TEXT = "8000/api/v1/emotion/text";
    public static final String PATH_IMAGE = "8001/api/v1/emotion/image";
    public static final String PATH_AUDIO_LOCAL = "8002/api/v1/emotion/audio/local";
    public static final String PATH_VIDEO_LOCAL = "8003/api/v1/emotion/video/local";

}