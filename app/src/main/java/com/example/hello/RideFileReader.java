package com.example.hello;

import com.example.hello.data.local.entity.RideEntity;
import com.example.hello.data.repository.RideRepository;
import java.io.*;

final class RideFileReader {
    // SAF 文件可能来自云盘，不能从 URI 推断本机路径。
    static RideEntity read(InputStream source, File cache, RideRepository rides, String user) throws Exception {
        if (source == null) throw new IOException("无法打开所选文件");
        File file = File.createTempFile("ride-", ".fit", cache);
        try {
            try (OutputStream out = new BufferedOutputStream(new FileOutputStream(file))) {
                byte[] buffer = new byte[16384];
                int total = 0;
                for (int n; (n = source.read(buffer)) != -1;) {
                    total += n;
                    if (total > 32 * 1024 * 1024) throw new IOException("请选择不超过 32 MB 的文件");
                    out.write(buffer, 0, n);
                }
            }
            try (BufferedInputStream input = new BufferedInputStream(new FileInputStream(file))) {
                input.mark(16);
                DataInputStream data = new DataInputStream(input);
                if (file.length() >= 12) {
                    data.readLong();
                    if (data.readInt() == 0x2E464954) return rides.importFit(user, file); // .FIT
                }
                input.reset();
                return rides.saveRecording(user, GpxReader.read(input), "GPX");
            }
        } catch (org.xmlpull.v1.XmlPullParserException | java.text.ParseException | NumberFormatException e) {
            throw new IOException("请选择有效的 FIT 或 GPX 骑行记录", e);
        } finally {
            if (!file.delete()) android.util.Log.w("RideImport", "临时文件清理失败");
        }
    }
}
