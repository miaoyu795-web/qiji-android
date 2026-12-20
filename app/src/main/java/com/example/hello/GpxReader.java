package com.example.hello;

import android.location.Location;
import android.util.Xml;

import com.example.hello.domain.fit.ParsedRide;
import com.example.hello.domain.fit.RecordPoint;

import org.xmlpull.v1.XmlPullParser;

import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 仅导入单段且带真实时间戳的 GPX 轨迹，不补造时间或跨段连线。 */
final class GpxReader {
    static ParsedRide read(InputStream input) throws Exception {
        XmlPullParser xml = Xml.newPullParser();
        xml.setInput(input, null);
        if (xml.nextTag() != XmlPullParser.START_TAG || !"gpx".equals(xml.getName()))
            throw new IOException("请选择 FIT 或 GPX 骑行文件");
        List<RecordPoint> points = new ArrayList<>();
        double distance = 0;
        float[] length = new float[1];
        SimpleDateFormat utc = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US);
        utc.setLenient(false);
        boolean segment = false;
        for (int event = xml.next(); event != XmlPullParser.END_DOCUMENT; event = xml.next()) {
            if (event != XmlPullParser.START_TAG) continue;
            if ("trkseg".equals(xml.getName())) {
                if (segment) throw new IOException("暂时仅支持单段 GPX 轨迹");
                segment = true;
            }
            if (!"trkpt".equals(xml.getName())) continue;
            if (points.size() >= 100000) throw new IOException("轨迹点超过 10 万，请分段导入");
            double lat = Double.parseDouble(xml.getAttributeValue(null, "lat"));
            double lon = Double.parseDouble(xml.getAttributeValue(null, "lon"));
            if (!(Math.abs(lat) <= 90 && Math.abs(lon) <= 180)) throw new IOException("坐标超出范围");
            int depth = xml.getDepth();
            Long time = null;
            Double altitude = null;
            Integer power = null, hr = null;
            while (xml.next() != XmlPullParser.END_DOCUMENT) {
                if (xml.getEventType() == XmlPullParser.END_TAG && xml.getDepth() == depth) break;
                if (xml.getEventType() != XmlPullParser.START_TAG) continue;
                switch (xml.getName()) {
                    case "time":
                        String stamp = xml.nextText().trim();
                        if (!stamp.matches(".{19}([.][0-9]+)?(Z|[+-][0-9]{2}:[0-9]{2})"))
                            throw new IOException("轨迹时间缺少时区");
                        String zone = stamp.substring(stamp.endsWith("Z") ? stamp.length()-1 : stamp.length()-6);
                        String fraction = stamp.charAt(19)=='.' ? stamp.substring(20, stamp.length()-zone.length()) : "";
                        time = utc.parse(stamp.substring(0,19)+"."+(fraction+"000").substring(0,3)+zone).getTime();
                        break;
                    case "ele": altitude = Double.valueOf(xml.nextText().trim()); break;
                    case "power": power = Integer.valueOf(xml.nextText().trim()); break;
                    case "hr": hr = Integer.valueOf(xml.nextText().trim()); break;
                }
            }
            if (time == null) throw new IOException("需要包含时间戳的 GPX 骑行记录");
            if (!points.isEmpty()) {
                RecordPoint last = points.get(points.size()-1);
                if (time <= last.timestamp) throw new IOException("轨迹时间必须递增");
                Location.distanceBetween(last.latitude, last.longitude, lat, lon, length);
                distance += length[0];
            }
            points.add(new RecordPoint(time, power, hr, lat, lon, null, altitude));
        }
        if (points.size() < 2) throw new IOException("未找到完整 GPX 轨迹");
        long start = points.get(0).timestamp;
        return new ParsedRide(points, distance, (points.get(points.size()-1).timestamp-start)/1000, start);
    }
}
