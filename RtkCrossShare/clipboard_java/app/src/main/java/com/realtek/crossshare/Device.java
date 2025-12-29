package com.realtek.crossshare;


public class Device {

    private String name;
    private String ip;
    private int iconResId;
    private String id;
    private String platform;
    private String sourcePortType;
    private String version;
    private long timeStamp;

    public Device(String name, String ip, int iconResId, String id,
                  String platform, String sourcePortType, String version, long timeStamp) {
        this.name = name;
        this.ip = ip;
        this.iconResId = iconResId;
        this.id = id;
        this.platform = platform;
        this.sourcePortType = sourcePortType;
        this.version = version;
        this.timeStamp = timeStamp;
    }

    public String getName() { return name; }
    public String getIp() { return ip; }
    public int getIconResId() { return iconResId; }
    public String getId() { return id; }
    public String getPlatform() { return platform; }
    public String getSourcePortType() { return sourcePortType; }
    public String getVersion() { return version; }
    public long getTimeStamp() { return timeStamp; }

}
