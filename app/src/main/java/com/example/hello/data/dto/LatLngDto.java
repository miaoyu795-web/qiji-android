package com.example.hello.data.dto;

/** 原始轨迹坐标，单位为十进制度。 */
public final class LatLngDto {
    public final double latitude;
    public final double longitude;

    public LatLngDto(double latitude, double longitude) {
        this.latitude = latitude;
        this.longitude = longitude;
    }
}
