package com.example.hello.domain.fit;

import java.io.File;
import java.io.IOException;

/** 由 FIT 模块提供解码实现。 */
@FunctionalInterface
public interface FitParserService {
    ParsedRide parse(File fitFile) throws IOException;
}
