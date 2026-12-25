# 轻仓 StorageLite

轻量的 Android 存储管理工具。用系统接口观察应用数据增长，按需备份安装包。无需 Root，不申请网络权限，没有常驻服务。

[下载 APK](https://github.com/githubxander1/StorageLite/releases/latest) · Android 11 及以上 · [MIT 许可证](LICENSE)

## 使用

1. 启动后按提示允许「使用情况访问」，建立首份空间记录。在设置页开启通知。
2. 概览显示剩余空间和数据增长前十。首次使用没有历史对比，选择「首次以来」可以查看基线后的变化。至少采样三天且可用空间下降时，才会给出粗略预测。
3. 在应用页按占用、增长量、增长率或低频筛选。点击应用可查看历史、设置预算或忽略提醒。应用数据包含缓存，本体更新单独计算。
4. 在备份页选择应用，保持页面打开直到校验完成。文件保存在 Download/StorageLite。单包保存为 APK，拆分包打包为 ZIP，需要解压并成组安装。

**安装包不包含聊天记录、登录状态或其他私有数据。恢复出厂设置会清除本机备份，请事先复制到其他设备。** 历史和设置仅保存在本机。

默认每 24 小时由系统调度，可能延迟。低于 15 GiB 或日增长达到 500 MiB 时提醒，可修改阈值。未授予使用情况访问时，可选用 Shizuku 读取可能滞后的系统快照，不计入应用历史。

## 从源码构建

Windows PowerShell，JDK 17，Android SDK Platform 34 和 Build Tools 34.0.0。设置 JAVA_HOME 和 ANDROID_HOME 后运行以下命令。

~~~powershell
javac -encoding UTF-8 -d tests Calc.java Test.java
java -ea -cp tests local.storagelite.Test
./build.ps1
~~~

输出 StorageLite.apk。脚本使用本机 Android 调试密钥签名，自行构建的包可能无法直接覆盖已安装版本。请妥善保管签名密钥。

lib 中的 api、aidl、provider 和 shared JAR 来自 [Shizuku API](https://github.com/RikkaApps/Shizuku-API) 13.1.5 在 Maven Central 发布的 AAR 内的 classes.jar，适用 [MIT 许可证](LICENSE-Shizuku)。
