package com.example.hello.domain.fit;

import com.garmin.fit.Decode;
import com.garmin.fit.MesgBroadcaster;
import com.garmin.fit.RecordMesg;
import com.garmin.fit.RecordMesgListener;
import com.garmin.fit.SessionMesg;
import com.garmin.fit.SessionMesgListener;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

public final class GarminFitParser implements FitParserService {
    @Override public ParsedRide parse(File file) throws IOException {
        try {
            try (InputStream stream = new BufferedInputStream(new FileInputStream(file))) {
                if (!new Decode().checkFileIntegrity(stream)) throw new IOException("FIT 文件不完整或校验失败");
            }
            Decode decoder = new Decode();
            MesgBroadcaster events = new MesgBroadcaster(decoder);
            Recording data = new Recording();
            events.addListener((RecordMesgListener) data::add);
            events.addListener((SessionMesgListener) data.sessions::add);
            try (InputStream stream = new BufferedInputStream(new FileInputStream(file))) {
                if (!decoder.read(stream, events, events)) throw new IOException("FIT 解码未完成");
            }
            return data.finish();
        } catch (RuntimeException e) {
            throw new IOException("无法解析 FIT，请选择有效的骑行活动文件", e);
        }
    }

    private static Double degrees(Integer raw) {
        return raw == null ? null : raw * (180.0 / 2147483648.0);
    }

    private static Double measurement(Float enhanced, Float standard) {
        Float value = enhanced == null ? standard : enhanced;
        return value == null ? null : value.doubleValue();
    }

    private static final class Recording {
        final List<RecordPoint> points = new ArrayList<>();
        final List<SessionMesg> sessions = new ArrayList<>();
        double distance;
        void add(RecordMesg m) {
            if (m.getTimestamp() == null) return;
            if (points.size() >= 100000) throw new IllegalArgumentException("Too many points");
            long time = m.getTimestamp().getDate().getTime();
            if (!points.isEmpty() && time < points.get(points.size()-1).timestamp)
                throw new IllegalArgumentException("Unordered records");
            if (m.getDistance() != null) distance = m.getDistance();
            Short hr = m.getHeartRate();
            points.add(new RecordPoint(time, m.getPower(), hr == null ? null : hr.intValue(),
                    degrees(m.getPositionLat()), degrees(m.getPositionLong()),
                    measurement(m.getEnhancedSpeed(), m.getSpeed()),
                    measurement(m.getEnhancedAltitude(), m.getAltitude())));
        }

        ParsedRide finish() throws IOException {
            if (points.isEmpty()) throw new IOException("FIT 中没有带时间的活动记录");
            if (sessions.size() > 1) throw new IOException("请导入单次骑行的 FIT 文件");
            long start = points.get(0).timestamp;
            SessionMesg s = sessions.isEmpty() ? null : sessions.get(0);
            if (s != null && s.getStartTime() != null)
                start = Math.min(start, s.getStartTime().getDate().getTime());
            if (s != null && s.getTotalDistance() != null) distance = s.getTotalDistance();
            long seconds = s != null && s.getTotalTimerTime() != null
                    ? Math.round(s.getTotalTimerTime()) : (points.get(points.size()-1).timestamp-start)/1000;
            return new ParsedRide(points, distance, seconds, start);
        }
    }
}
