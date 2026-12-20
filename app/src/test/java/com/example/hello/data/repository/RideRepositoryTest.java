package com.example.hello.data.repository;

import androidx.room.Room;

import com.example.hello.data.dto.LatLngDto;
import com.example.hello.data.local.AppDatabase;
import com.example.hello.data.local.entity.BestRecordEntity;
import com.example.hello.data.local.entity.MetricType;
import com.example.hello.data.local.entity.RideEntity;
import com.example.hello.data.local.entity.TrackPointEntity;
import com.example.hello.data.local.entity.UserEntity;
import com.example.hello.domain.fit.ParsedRide;
import com.example.hello.domain.fit.RecordPoint;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class RideRepositoryTest {
    private AppDatabase db;
    private RideRepository repository;
    private ParsedRide parsed;
    private final UserEntity owner = new UserEntity("owner");
    private String viewer = owner.userId;
    private final File file = new File("ride.fit");

    @Before
    public void setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase.class)
                .allowMainThreadQueries().build();
        db.userDao().insert(owner);
        repository = new RideRepository(db, input -> {
            assertEquals(file, input);
            return parsed;
        }, () -> viewer);
    }

    @After
    public void close() {
        db.close();
    }

    private RideEntity ride(long start, int watts, int speed, int count) throws IOException {
        List<RecordPoint> points = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double longitude = Math.toDegrees(i * speed / 6371008.8);
            points.add(new RecordPoint(start + i * 1000L, watts, 140,
                    0.0, longitude, (double) speed, 20.0));
        }
        parsed = new ParsedRide(points, (count - 1) * speed, count - 1, start);
        return repository.importFit(owner.userId, file);
    }

    private TrackPointEntity point(long time, Double latitude, Double longitude) {
        TrackPointEntity point = new TrackPointEntity("route");
        point.timestamp = time;
        point.latitude = latitude;
        point.longitude = longitude;
        return point;
    }

    @Test
    public void polylineSortsThreePointsByTimestamp() {
        db.rideDao().insert(new RideEntity("route", owner.userId));
        db.trackPointDao().insertAll(Arrays.asList(
                point(3000, 31.2, 121.2), point(1000, 31.3, 121.1), point(2000, 31.1, 121.3)));
        List<LatLngDto> line = repository.getTrackPolyline("route");
        assertEquals(3, line.size());
        assertEquals(31.3, line.get(0).latitude, 0);
        assertEquals(121.1, line.get(0).longitude, 0);
        assertEquals(31.1, line.get(1).latitude, 0);
        assertEquals(121.3, line.get(1).longitude, 0);
        assertEquals(31.2, line.get(2).latitude, 0);
        assertEquals(121.2, line.get(2).longitude, 0);
    }

    @Test
    public void polylineHandlesMissingEmptyAndInvalidCoordinates() {
        assertTrue(repository.getTrackPolyline("route").isEmpty());
        db.rideDao().insert(new RideEntity("route", owner.userId));
        assertTrue(repository.getTrackPolyline("route").isEmpty());
        db.trackPointDao().insertAll(Arrays.asList(point(1, null, 10.0), point(2, 91.0, 0.0),
                point(3, 0.0, null), point(4, 0.0, -181.0)));
        assertTrue(repository.getTrackPolyline("route").isEmpty());
        db.trackPointDao().insertAll(Arrays.asList(point(5, 0.0, 0.0), point(5, -20.0, 10.0)));
        List<LatLngDto> line = repository.getTrackPolyline("route");
        assertEquals(2, line.size());
        assertEquals(0.0, line.get(0).latitude, 0);
        assertEquals(-20.0, line.get(1).latitude, 0);
    }

    @Test
    public void polylineRechecksSharingAndCurrentViewer() {
        RideEntity ride = new RideEntity("route", owner.userId);
        ride.isPublic = true;
        db.rideDao().insert(ride);
        db.trackPointDao().insertAll(Collections.singletonList(point(1, 30.0, 120.0)));
        viewer = "other";
        assertTrue(repository.getTrackPolyline("route").isEmpty());
        owner.shareRides = true;
        db.userDao().update(owner);
        assertEquals(1, repository.getTrackPolyline("route").size());
        viewer = null;
        assertTrue(repository.getTrackPolyline("route").isEmpty());
        assertTrue(new RideRepository(db, input -> parsed).getTrackPolyline("route").isEmpty());
    }

    private BestRecordEntity best(MetricType type) {
        List<BestRecordEntity> rows = db.bestRecordDao().loadByUserAndType(owner.userId, type);
        assertEquals(1, rows.size());
        return rows.get(0);
    }

    @Test
    public void ownerCanReadImportedRideTrackAndRecords() throws IOException {
        RideEntity ride = ride(1000, 300, 10, 1200);
        RideEntity stored = repository.loadRide("owner", ride.rideId).get();
        assertEquals("ride.fit", stored.sourceFileName);
        assertEquals(11990, stored.totalDistanceMeters, 0);
        assertEquals(1199, stored.totalDurationSeconds);
        assertEquals(1201000L, stored.endTime);
        assertEquals(stored.endTime, best(MetricType.POWER_20MIN).achievedAt);
        assertEquals(stored.endTime, best(MetricType.FTP).achievedAt);
        assertEquals(stored.startTime, best(MetricType.POWER_MAX).achievedAt);
        assertFalse(stored.isPublic);
        List<TrackPointEntity> points = repository.loadTrackPoints("owner", ride.rideId);
        assertEquals(1200, points.size());
        assertEquals(Integer.valueOf(300), points.get(0).powerWatts);
        assertEquals(1200000, points.get(1199).timestamp);
        assertEquals(9, repository.loadBestRecords("owner", "owner").size());
        assertEquals(285, best(MetricType.FTP).value, 0);
        assertEquals(10, best(MetricType.DIST_1K).value, 1e-9);
        assertEquals("m/s", best(MetricType.DIST_1K).unit);
        assertEquals(1, repository.loadRides("owner", "owner").size());
    }

    @Test
    public void allReadPathsRespectCurrentSwitchesAndRideVisibility() throws IOException {
        RideEntity visible = new RideEntity("public", owner.userId);
        visible.isPublic = true;
        db.rideDao().insert(visible);
        db.trackPointDao().insertAll(java.util.Collections.singletonList(new TrackPointEntity("public")));
        RideEntity hidden = ride(0, 200, 5, 10);
        assertTrue(repository.loadRides("other", "owner").isEmpty());
        assertFalse(repository.loadRide("other", "public").isPresent());
        assertTrue(repository.loadTrackPoints("other", "public").isEmpty());
        assertTrue(repository.loadBestRecords("other", "owner").isEmpty());

        owner.shareRides = true;
        db.userDao().update(owner);
        assertEquals(1, repository.loadRides("other", "owner").size());
        assertTrue(repository.loadRide("other", "public").isPresent());
        assertEquals(1, repository.loadTrackPoints("other", "public").size());
        assertFalse(repository.loadRide("other", hidden.rideId).isPresent());
        assertTrue(repository.loadTrackPoints("other", hidden.rideId).isEmpty());
        assertTrue(repository.loadBestRecords("other", "owner").isEmpty());

        owner.shareBestRecords = true;
        owner.shareRides = false;
        db.userDao().update(owner);
        assertFalse(repository.loadBestRecords("other", "owner").isEmpty());
        assertTrue(repository.loadTrackPoints("other", "public").isEmpty());
        assertTrue(repository.loadRides("other", "owner").isEmpty());
        assertFalse(repository.loadRide("other", "public").isPresent());
        owner.shareBestRecords = false;
        db.userDao().update(owner);
        assertTrue(repository.loadBestRecords("other", "owner").isEmpty());
        assertFalse(repository.loadBestRecords("owner", "owner").isEmpty());
    }

    @Test
    public void differentRidersKeepSeparatePersonalBests() throws IOException {
        RideEntity first = ride(1000, 200, 10, 10);
        UserEntity other = new UserEntity("other");
        db.userDao().insert(other);
        parsed = new ParsedRide(java.util.Collections.singletonList(
                new RecordPoint(5000, 500, null, null, null, null, null)), 0, 1, 5000);
        RideEntity second = repository.importFit(other.userId, file);

        assertEquals(first.rideId, best(MetricType.POWER_MAX).rideId);
        assertEquals(200, best(MetricType.POWER_MAX).value, 0);
        List<BestRecordEntity> records = repository.loadBestRecords("other", "other");
        assertEquals(1, records.size());
        assertEquals(second.rideId, records.get(0).rideId);
        assertEquals(500, records.get(0).value, 0);
        assertTrue(repository.loadBestRecords("owner", "other").isEmpty());
        assertFalse(repository.loadRide("other", first.rideId).isPresent());
        assertTrue(repository.loadTrackPoints("owner", second.rideId).isEmpty());
    }

    @Test
    public void existingDuplicateMetricsExposeOnlyTheBestAndKeepItsSourceOnTie() throws IOException {
        RideEntity original = ride(1000, 300, 0, 1);
        RideEntity slower = ride(5000, 200, 0, 1);
        BestRecordEntity duplicate = new BestRecordEntity("owner", slower.rideId, MetricType.POWER_MAX);
        duplicate.value = 200;
        duplicate.unit = "W";
        db.bestRecordDao().insert(duplicate);
        ride(9000, 300, 0, 1);
        List<BestRecordEntity> records = repository.loadBestRecords("owner", "owner");
        assertEquals(1, records.size());
        assertEquals(original.rideId, records.get(0).rideId);
        assertEquals(1000L, records.get(0).achievedAt);
        RideEntity improved = ride(12000, 400, 0, 1);
        records = repository.loadBestRecords("owner", "owner");
        assertEquals(1, records.size());
        assertEquals(improved.rideId, records.get(0).rideId);
        assertEquals(12000L, records.get(0).achievedAt);
    }

    @Test
    public void parserFailureOrEmptyInputDoesNotWriteData() {
        RideRepository failing = new RideRepository(db, input -> {
            throw new IOException("Cannot read samples");
        });
        assertThrows(IOException.class, () -> failing.importFit("owner", file));
        parsed = new ParsedRide(java.util.Collections.emptyList(), 0, 0, 0);
        assertThrows(IOException.class, () -> repository.importFit("owner", file));
        assertTrue(repository.loadRides("owner", "owner").isEmpty());
        assertTrue(repository.loadBestRecords("owner", "owner").isEmpty());
    }

    @Test
    public void onlyImprovedMetricsChangeSourceAndAchievementTime() throws IOException {
        RideEntity first = ride(0, 200, 10, 1200);
        long ftpId = best(MetricType.FTP).id;
        RideEntity second = ride(2000000, 300, 5, 1200);
        BestRecordEntity ftp = best(MetricType.FTP);
        assertEquals(ftpId, ftp.id);
        assertEquals(285, ftp.value, 0);
        assertEquals(second.rideId, ftp.rideId);
        assertEquals(3200000, ftp.achievedAt);
        assertEquals(first.rideId, best(MetricType.DIST_1K).rideId);
        assertEquals(100000, best(MetricType.DIST_1K).achievedAt);

        RideEntity faster = ride(4000000, 100, 20, 101);
        assertEquals(faster.rideId, best(MetricType.DIST_1K).rideId);
        assertEquals(4050000, best(MetricType.DIST_1K).achievedAt);
        assertEquals(second.rideId, best(MetricType.POWER_MAX).rideId);
        assertEquals(second.rideId, best(MetricType.FTP).rideId);
    }

    @Test
    public void worseAndEqualRidesKeepOriginalRecords() throws IOException {
        RideEntity original = ride(0, 250, 10, 1200);
        List<BestRecordEntity> before = repository.loadBestRecords("owner", "owner");
        ride(2000000, 100, 5, 1200);
        ride(4000000, 250, 10, 1200);
        assertEquals(3, repository.loadRides("owner", "owner").size());
        assertEquals(before.size(), repository.loadBestRecords("owner", "owner").size());
        for (BestRecordEntity record : before) {
            BestRecordEntity current = best(record.metricType);
            assertEquals(original.rideId, current.rideId);
            assertEquals(record.achievedAt, current.achievedAt);
            assertEquals(record.value, current.value, 0);
        }
    }

    @Test
    public void failedBestRecordWriteRollsBackRideAndTrack() throws IOException {
        db.getOpenHelper().getWritableDatabase().execSQL(
                "CREATE TRIGGER reject_record BEFORE INSERT ON best_records "
                        + "BEGIN SELECT RAISE(ABORT, 'reject record'); END");
        assertThrows(android.database.sqlite.SQLiteException.class, () -> ride(0, 250, 10, 10));
        assertTrue(db.rideDao().loadByUser("owner").isEmpty());
        try (android.database.Cursor cursor = db.getOpenHelper().getReadableDatabase()
                .query("SELECT COUNT(*) FROM track_points")) {
            assertTrue(cursor.moveToFirst());
            assertEquals(0, cursor.getInt(0));
        }
    }
}
