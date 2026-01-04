package com.affect.sdk.contracts;

public class WsMessages {
    
    // 消息类型
    public static final String TYPE_INIT = "init";
    public static final String TYPE_ACK = "ack";
    public static final String TYPE_IMAGE = "image";
    public static final String TYPE_AUDIO = "audio";
    public static final String TYPE_VIDEO = "video";
    public static final String TYPE_RESULT = "result";
    public static final String TYPE_HEARTBEAT = "heartbeat";
    public static final String TYPE_ERROR = "error";
    public static final String TYPE_CLOSE = "close";
    public static final String TYPE_LIMIT = "limit";
    
    // 模式
    public static final String MODE_IMAGE = "image";
    public static final String MODE_AUDIO = "audio";
    public static final String MODE_VIDEO = "video";
    public static final String MODE_MULTI = "multi";
    
    public static class InitMessage {
        public String type = TYPE_INIT;
        public String mode;
        public String trace_id;
        public ClientInfo client;
        public Limits limits;
        
        public static class ClientInfo {
            public String ver = "0.3";
            public String platform = "android";
        }
        
        public static class Limits {
            public int max_fps;
            public String max_resolution;
        }
    }
    
    public static class AckMessage {
        public String type = TYPE_ACK;
        public Limits limits;
        public ServerInfo server;
        
        public static class Limits {
            public int max_fps;
            public String max_resolution;
            public int jpeg_quality_max;
        }
        
        public static class ServerInfo {
            public int qps;
            public double gpu_util;
        }
    }
    
    public static class ImageMessage {
        public String type = TYPE_IMAGE;
        public String payload;
        public long ts;
    }
    
    public static class AudioMessage {
        public String type = TYPE_AUDIO;
        public String codec;
        public String payload;
        public long ts;
    }
    
    public static class VideoMessage {
        public String type = TYPE_VIDEO;
        public String frame;
        public String audio;
        public long ts;
    }
    
    public static class ResultMessage {
        public String type = TYPE_RESULT;
        public String label;
        public java.util.Map<String, Float> scores;
        public String trace_id;
        public long ts;
    }
    
    public static class HeartbeatMessage {
        public String type = TYPE_HEARTBEAT;
        public long ts;
    }
    
    public static class ErrorMessage {
        public String type = TYPE_ERROR;
        public int code;
        public String message;
        public String trace_id;
    }
    
    public static class CloseMessage {
        public String type = TYPE_CLOSE;
        public String reason;
    }
    
    public static class LimitMessage {
        public String type = TYPE_LIMIT;
        public Integer max_fps;
        public String max_resolution;
        public Integer jpeg_quality_max;
    }
}