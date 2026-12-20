package com.example.hello;

import androidx.room.Room;
import com.example.hello.data.local.AppDatabase;
import com.example.hello.data.local.entity.RideEntity;
import com.example.hello.data.repository.RideRepository;
import com.example.hello.domain.fit.ParsedRide;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class GpxReaderTest {
    private ParsedRide parse(String end) throws Exception {
        String body = "<gpx><trk><trkseg><trkpt lat='0' lon='0'><time>2026-01-01T08:00:00.5+08:00</time>"
                + "<extensions><power>230</power></extensions></trkpt><trkpt lat='0' lon='0.01'><time>"
                + end + "</time></trkpt></trkseg></trk></gpx>";
        return GpxReader.read(new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
    }

    @Test public void readsTimeZonesAndMeters() throws Exception {
        ParsedRide ride = parse("2026-01-01T00:03:00.500Z");
        assertEquals(180, ride.totalDuration);
        assertEquals(1113, ride.totalDistance, 2);
        assertEquals(Integer.valueOf(230), ride.points.get(0).power);
        assertNull(ride.points.get(1).power);
    }

    @Test(expected = IOException.class) public void rejectsReversedTime() throws Exception {
        parse("2026-01-01T00:00:00Z");
    }

    @Test public void localSummaryAndTrackStaySeparate() throws Exception {
        AppDatabase db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase.class)
                .allowMainThreadQueries().build();
        try {
            RideRepository repo = new RideRepository(db, f -> { throw new AssertionError(); }, () -> "local");
            repo.logRide("local", System.currentTimeMillis(), 25000, 60);
            RideEntity summary = repo.loadRides("local", "local").get(0);
            assertEquals(3600, summary.totalDurationSeconds);
            assertTrue(repo.getTrackPolyline(summary.rideId).isEmpty());
            assertTrue(repo.loadBestRecords("local","local").isEmpty());
            RideEntity track = repo.saveRecording("local", parse("2026-01-01T00:03:00.500Z"), "GPX");
            assertEquals(2, repo.getTrackPolyline(track.rideId).size());
            assertFalse(repo.loadBestRecords("local","local").isEmpty());
        } finally {
            db.close();
        }
    }
}
