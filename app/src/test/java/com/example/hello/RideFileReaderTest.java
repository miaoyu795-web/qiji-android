package com.example.hello;

import androidx.room.Room;
import com.example.hello.data.local.AppDatabase;
import com.example.hello.data.local.entity.RideEntity;
import com.example.hello.data.repository.RideRepository;
import com.example.hello.domain.fit.GarminFitParser;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.io.*;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=36)
public class RideFileReaderTest {
    private AppDatabase db;
    private RideRepository rides;
    private File cache;

    @Before public void setup() {
        android.app.Application app = RuntimeEnvironment.getApplication();
        db = Room.inMemoryDatabaseBuilder(app,AppDatabase.class).allowMainThreadQueries().build();
        rides = new RideRepository(db,new GarminFitParser(),()->"me");
        cache = app.getCacheDir();
    }

    @After public void close() { db.close(); }

    @Test public void importsActualFit() throws Exception {
        String sample = System.getenv("FIT_SAMPLE");
        Assume.assumeNotNull(sample);
        try (InputStream in = new FileInputStream(sample)) {
            RideEntity ride = RideFileReader.read(in,cache,rides,"me");
            assertTrue(ride.totalDistanceMeters > 0);
            assertTrue(ride.totalDurationSeconds > 0);
            assertFalse(rides.getTrackPolyline(ride.rideId).isEmpty());
            assertFalse(rides.loadBestRecords("me","me").isEmpty());
            long last = 0;
            for (var point : rides.loadTrackPoints("me",ride.rideId)) {
                assertTrue(point.timestamp > last);
                last = point.timestamp;
            }
        }
    }

    @Test public void importsGpx() throws Exception {
        String xml = "<gpx><trk><trkseg><trkpt lat='0' lon='0'><time>2026-01-01T00:00:00Z</time></trkpt>"
                + "<trkpt lat='0' lon='0.01'><time>2026-01-01T00:03:00Z</time></trkpt></trkseg></trk></gpx>";
        RideEntity ride = RideFileReader.read(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),cache,rides,"me");
        assertEquals(2,rides.getTrackPolyline(ride.rideId).size());
    }

    @Test public void rejectsNonRideXml() throws Exception {
        try {
            RideFileReader.read(new ByteArrayInputStream("<other/>".getBytes(StandardCharsets.UTF_8)),cache,rides,"me");
            fail();
        } catch (IOException expected) {
            assertTrue(rides.loadRides("me","me").isEmpty());
        }
    }
}
