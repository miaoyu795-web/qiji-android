# 骑迹 · Qiji Android

<img src="app/src/main/res/drawable-nodpi/alpine.png" alt="骑迹山地骑行封面" width="800">

骑迹是一款用 Java 和 Room 开发的本地骑行记录应用。打开主页，选择「导入 FIT / GPX」，即可从手机文件中读取骑行记录，查看轨迹并计算个人最好成绩。

## 功能

- 手动记录里程和时长，查看每周目标进度。手动记录不参与最好成绩计算。
- 导入单次 FIT 活动或带时间戳的单段 GPX，文件上限 32 MB，最多 10 万个记录点。
- 根据定位点计算 1、5、20、50、100 公里最快用时。含功率的活动支持峰值、3 秒、5 秒、10 秒、8 分钟、20 分钟最佳功率和 FTP 估算。
- 预览轨迹，编辑个人资料，分别设置骑行与最好记录的分享偏好。
- 本地论坛支持发帖、评论和点赞。当前没有云端同步、跨设备社交或高德导航。

## 构建与测试

使用 Android Studio 打开根目录，安装 Android SDK Platform 37，并使用 JDK 25 运行 Gradle。应用最低支持 API 24，Java 源码级别为 11。首次构建需要联网下载依赖。

在 Windows PowerShell 中运行

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

在 macOS 或 Linux 中运行

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

调试 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。应用包名为 `com.example.hello`。

真实 FIT 集成测试读取环境变量 `FIT_SAMPLE` 指向的本机文件。请选择带定位、严格递增时间戳且可产生成绩的骑行活动。未设置时跳过该项。请勿提交含私人轨迹的文件。

## 许可

项目代码采用 [MIT 许可证](LICENSE)。第三方组件保留各自的许可证，包括 [Garmin FIT SDK](https://github.com/garmin/fit-java-sdk/blob/main/LICENSE.txt) 和 [Gradle Wrapper](https://github.com/gradle/gradle/blob/master/LICENSE)。应用图标与封面由 AI 生成。
