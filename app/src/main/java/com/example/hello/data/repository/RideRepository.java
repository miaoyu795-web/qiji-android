package com.example.hello.data.repository;

import com.example.hello.data.dto.LatLngDto;
import com.example.hello.data.local.AppDatabase;
import com.example.hello.data.local.dao.BestRecordDao;
import com.example.hello.data.local.entity.BestRecordEntity;
import com.example.hello.data.local.entity.MetricType;
import com.example.hello.data.local.entity.RideEntity;
import com.example.hello.data.local.entity.TrackPointEntity;
import com.example.hello.data.local.entity.UserEntity;
import com.example.hello.domain.fit.FitParserService;
import com.example.hello.domain.fit.ParsedRide;
import com.example.hello.domain.fit.RecordPoint;
import com.example.hello.domain.metrics.DistanceBestRecord;
import com.example.hello.domain.metrics.DistanceMetricsCalculator;
import com.example.hello.domain.metrics.FtpCalculator;
import com.example.hello.domain.metrics.PowerBestRecord;
import com.example.hello.domain.metrics.PowerMetricsCalculator;
import com.example.hello.domain.privacy.PrivacyPolicyEngine;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** 同步调用，需在工作线程运行。查看者和导入者 ID 应取自当前登录会话。 */
public final class RideRepository {
    private final AppDatabase db;
    private final FitParserService parser;
    private final Supplier<String> currentUserId;
    private final PrivacyPolicyEngine policy = new PrivacyPolicyEngine();
    private final PowerMetricsCalculator power = new PowerMetricsCalculator();
    private final DistanceMetricsCalculator distance = new DistanceMetricsCalculator();
    private final FtpCalculator ftp = new FtpCalculator();

    public RideRepository(AppDatabase db, FitParserService parser) {
        this(db, parser, () -> null);
    }

    /** 地图查询每次从登录会话获取查看者 ID，退出登录后应返回 null。 */
    public RideRepository(AppDatabase db, FitParserService parser, Supplier<String> currentUserId) {
        this.db = Objects.requireNonNull(db);
        this.parser = Objects.requireNonNull(parser);
        this.currentUserId = Objects.requireNonNull(currentUserId);
    }

    public RideEntity importFit(String userId, File fitFile) throws IOException {
        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing user ID");
        }
        return saveRecording(userId, parser.parse(fitFile), fitFile.getName());
    }

    public RideEntity saveRecording(String userId, ParsedRide parsed, String sourceName) throws IOException {
        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing user ID");
        }
        if (parsed == null || parsed.points.isEmpty() || parsed.points.contains(null)
                || !Double.isFinite(parsed.totalDistance)
                || parsed.totalDistance < 0 || parsed.totalDuration < 0
                || parsed.startTime > parsed.points.get(0).timestamp) {
            throw new IOException("Invalid ride data");
        }

        RideEntity ride = new RideEntity(UUID.randomUUID().toString(), userId);
        ride.startTime = parsed.startTime;
        ride.endTime = endTime(parsed);
        ride.totalDistanceMeters = parsed.totalDistance;
        ride.totalDurationSeconds = parsed.totalDuration;
        ride.sourceFileName = sourceName;
        ride.importedAt = System.currentTimeMillis();

        List<BestRecordEntity> candidates = calculateRecords(ride, parsed.points);
        List<TrackPointEntity> track = new ArrayList<>(parsed.points.size());
        for (RecordPoint point : parsed.points) {
            TrackPointEntity row = new TrackPointEntity(ride.rideId);
            row.timestamp = point.timestamp;
            row.powerWatts = point.power;
            row.heartRate = point.heartRate;
            row.latitude = point.latitude;
            row.longitude = point.longitude;
            row.speed = point.speed;
            row.altitude = point.altitude;
            track.add(row);
        }

        db.runInTransaction(() -> {
            db.rideDao().insert(ride);
            db.trackPointDao().insertAll(track);
            saveImprovements(userId, candidates);
        });
        return ride;
    }

    /** 手动记录只有汇总数据，不参与功率或距离最佳成绩计算。 */
    public void logRide(String userId, long end, double meters, int minutes) {
        if (userId == null || userId.trim().isEmpty() || !Double.isFinite(meters)
                || meters <= 0 || minutes <= 0) {
            throw new IllegalArgumentException("请填写有效的骑行距离和时长");
        }
        RideEntity ride = new RideEntity(UUID.randomUUID().toString(), userId);
        ride.endTime = end;
        ride.startTime = end - minutes * 60000L;
        ride.totalDurationSeconds = minutes * 60L;
        ride.totalDistanceMeters = meters;
        ride.importedAt = System.currentTimeMillis();
        db.rideDao().insert(ride);
    }

    private static long endTime(ParsedRide parsed) throws IOException {
        try {
            // 功率采样覆盖 [timestamp, timestamp + 1s)。暂停会使实际跨度长于计时时长。
            long sampleEnd = parsed.points.get(parsed.points.size() - 1).timestamp;
            for (int i = parsed.points.size() - 1; i >= 0; i--) {
                RecordPoint sample = parsed.points.get(i);
                if (sample.power != null) {
                    sampleEnd = Math.max(sampleEnd, Math.addExact(sample.timestamp, 1000L));
                    break;
                }
            }
            long timerEnd = Math.addExact(parsed.startTime, Math.multiplyExact(parsed.totalDuration, 1000L));
            return Math.max(sampleEnd, timerEnd);
        } catch (ArithmeticException overflow) {
            throw new IOException("Ride timestamps exceed the supported range", overflow);
        }
    }

    private List<BestRecordEntity> calculateRecords(RideEntity ride, List<RecordPoint> points) {
        List<BestRecordEntity> results = new ArrayList<>();
        for (PowerBestRecord best : power.calculateAll(points)) {
            long achievedAt = best.windowSeconds == 1 ? best.startTimestamp : best.endTimestamp;
            results.add(record(ride, powerType(best.windowSeconds), best.averagePowerWatts,
                    "W", achievedAt));
            if (best.windowSeconds == 1200) {
                results.add(record(ride, MetricType.FTP, ftp.estimateFtp(best.averagePowerWatts),
                        "W", best.endTimestamp));
            }
        }
        for (DistanceBestRecord best : distance.calculateAll(points)) {
            // 固定距离保存平均速度，越快数值越大。用时 = 目标米数 / value。
            if (best.durationSeconds > 0) {
                results.add(record(ride, distanceType((int) best.targetMeters),
                        best.targetMeters / best.durationSeconds, "m/s", best.endTimestamp));
            }
        }
        return results;
    }

    private static BestRecordEntity record(RideEntity ride, MetricType type, double value,
                                            String unit, long achievedAt) {
        BestRecordEntity result = new BestRecordEntity(ride.userId, ride.rideId, type);
        result.value = value;
        result.achievedAt = achievedAt;
        result.unit = unit;
        return result;
    }

    // 兼容同一指标已有多行的数据库，读取和更新使用同一个最优值。
    private Map<MetricType, BestRecordEntity> bestByType(String userId) {
        Map<MetricType, BestRecordEntity> existing = new EnumMap<>(MetricType.class);
        for (BestRecordEntity row : db.bestRecordDao().loadByUser(userId)) {
            BestRecordEntity old = existing.get(row.metricType);
            if (old == null || row.value > old.value || (row.value == old.value && row.id < old.id)) {
                existing.put(row.metricType, row);
            }
        }
        return existing;
    }

    // 读取、比较、写入均在导入事务内。相同值保留原骑行和达成时间。
    private void saveImprovements(String userId, List<BestRecordEntity> candidates) {
        BestRecordDao dao = db.bestRecordDao();
        Map<MetricType, BestRecordEntity> existing = bestByType(userId);
        for (BestRecordEntity candidate : candidates) {
            BestRecordEntity old = existing.get(candidate.metricType);
            if (old == null) {
                dao.insert(candidate);
            } else if (candidate.value > old.value) {
                candidate.id = old.id;
                dao.update(candidate);
            }
        }
    }

    public List<RideEntity> loadRides(String viewerUserId, String targetUserId) {
        return db.runInTransaction(() -> {
            UserEntity user = db.userDao().loadById(targetUserId);
            if (!policy.canViewRides(viewerUserId, targetUserId, user)) {
                return Collections.emptyList();
            }
            List<RideEntity> visible = new ArrayList<>();
            for (RideEntity ride : db.rideDao().loadByUser(targetUserId)) {
                if (policy.canViewRide(viewerUserId, ride, user)) {
                    visible.add(ride);
                }
            }
            return visible;
        });
    }

    public Optional<RideEntity> loadRide(String viewerUserId, String rideId) {
        return db.runInTransaction(() -> visibleRide(viewerUserId, rideId));
    }

    private Optional<RideEntity> visibleRide(String viewerUserId, String rideId) {
        RideEntity ride = db.rideDao().loadById(rideId);
        if (ride == null || !policy.canViewRide(viewerUserId, ride, db.userDao().loadById(ride.userId))) {
            return Optional.empty();
        }
        return Optional.of(ride);
    }

    public List<TrackPointEntity> loadTrackPoints(String viewerUserId, String rideId) {
        return db.runInTransaction(() -> visibleRide(viewerUserId, rideId).isPresent()
                ? db.trackPointDao().loadByRide(rideId) : Collections.emptyList());
    }

    /** 按采样时间返回有效坐标。未登录、无权限、无轨迹时均返回空列表。 */
    public List<LatLngDto> getTrackPolyline(String rideId) {
        String viewer = currentUserId.get();
        if (viewer == null) {
            return Collections.emptyList();
        }
        return db.runInTransaction(() -> visibleRide(viewer, rideId).isPresent()
                ? db.trackPointDao().loadPolyline(rideId) : Collections.emptyList());
    }

    public List<BestRecordEntity> loadBestRecords(String viewerUserId, String targetUserId) {
        return db.runInTransaction(() -> {
            UserEntity user = db.userDao().loadById(targetUserId);
            return policy.canViewBestRecords(viewerUserId, targetUserId, user)
                    ? new ArrayList<>(bestByType(targetUserId).values()) : Collections.emptyList();
        });
    }

    private static MetricType powerType(int seconds) {
        switch (seconds) {
            case 1: return MetricType.POWER_MAX;
            case 3: return MetricType.POWER_3S;
            case 5: return MetricType.POWER_5S;
            case 10: return MetricType.POWER_10S;
            case 480: return MetricType.POWER_8MIN;
            case 1200: return MetricType.POWER_20MIN;
            default: throw new IllegalArgumentException("Unexpected power window: " + seconds);
        }
    }

    private static MetricType distanceType(int meters) {
        switch (meters) {
            case 1000: return MetricType.DIST_1K;
            case 5000: return MetricType.DIST_5K;
            case 20000: return MetricType.DIST_20K;
            case 50000: return MetricType.DIST_50K;
            case 100000: return MetricType.DIST_100K;
            default: throw new IllegalArgumentException("Unexpected distance: " + meters);
        }
    }
}
