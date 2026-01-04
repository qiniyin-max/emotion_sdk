package com.affect.sdk.core;

public class Error {
    // 网络错误
    public static final int NETWORK_ERROR = 1001;
    public static final int TIMEOUT_ERROR = 1002;
    
    // 编码错误
    public static final int ENCODING_ERROR = 2001;
    
    // 会话错误
    public static final int SESSION_DISCONNECTED = 3001;
    
    // 服务器错误
    public static final int SERVER_ERROR = 4001;
    
    // 参数错误
    public static final int INVALID_PARAMETER = 5001;
    
    // 权限错误
    public static final int PERMISSION_DENIED = 6001;
    
    public static String getErrorMessage(int code) {
        switch (code) {
            case NETWORK_ERROR:
                return "网络连接错误";
            case TIMEOUT_ERROR:
                return "请求超时";
            case ENCODING_ERROR:
                return "编码失败";
            case SESSION_DISCONNECTED:
                return "会话断开";
            case SERVER_ERROR:
                return "服务器错误";
            case INVALID_PARAMETER:
                return "参数无效";
            case PERMISSION_DENIED:
                return "权限被拒绝";
            default:
                return "未知错误";
        }
    }
}