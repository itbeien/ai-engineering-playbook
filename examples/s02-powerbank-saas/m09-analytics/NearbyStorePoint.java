package cn.itbeien.power.analytics.domain.model;

/**
 * 附近可借/可还门店地理坐标值对象（配合 PostgreSQL PostGIS ST_DWithin 空间查询）
 *
 * @author 贝恩聊架构
 */
public record NearbyStorePoint(
        String storeId,
        String storeName,
        double longitude,
        double latitude,
        int borrowableBatteryCount,
        int returnableSlotCount
) {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    public NearbyStorePoint {
        if (longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Invalid longitude: " + longitude);
        }
        if (latitude < -90.0 || latitude > 90.0) {
            throw new IllegalArgumentException("Invalid latitude: " + latitude);
        }
    }

    /**
     * Haversine 球面距离（单位：米），与 PostGIS ST_Distance(geography) 对齐校验。
     */
    public double distanceMetersTo(double userLng, double userLat) {
        double lat1 = Math.toRadians(this.latitude);
        double lat2 = Math.toRadians(userLat);
        double deltaLat = Math.toRadians(userLat - this.latitude);
        double deltaLng = Math.toRadians(userLng - this.longitude);
        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(deltaLng / 2) * Math.sin(deltaLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_METERS * c;
    }
}
