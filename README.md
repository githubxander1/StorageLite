# 轻仓 StorageLite

轻量的 Android 存储管理工具。用系统接口观察应用数据增长，按需备份安装包。无需 Root，不申请网络权限，没有常驻服务。

[下载 APK](https://github.com/githubxander1/StorageLite/releases/latest) · Android 11 及以上 · [MIT 许可证](LICENSE)

## 上次扫描以来新增的文件（1.2）

1. 首次打开「文件」页会建立清单，已有文件不会全部算作新增。每次重新启动轻仓后首次进入文件页，或点击右上角「刷新」时，会重新扫描。
2. 下载文件后点击「刷新」→「本次新增」。进入新增视图时自动取消时间限制，保留旧修改日期的文件也能找到。按钮数字为全部新增数量，列表统计会跟随筛选变化。
3. 可叠加「微信」、文件类型、搜索和排序。切换筛选或翻页不会改变基线。下一次完整扫描后，新增列表会更新为最近两次扫描之间的差异。

按主共享存储中的相对路径比较。重命名或移动到新路径会计为新增，原路径直接覆盖不会。清单只在本机应用私有目录保存路径、大小、时间与扫描标记，不保存文件内容，不上传。卸载或清除轻仓数据后需重新建立基线。

## 最近文件

在「文件」页按图片、音频、视频、文档或其他类型筛选，支持微信公开目录、名称和路径搜索、时间范围以及按大小排序。点击条目可复制路径，系统已收录且有适用查看器的文件可直接打开。

此页面单独申请「所有文件访问权限」。系统授予的权限包含写入能力，文件扫描只读取元数据，不删除、不上传。拒绝此权限不影响原有应用统计。按需扫描主共享存储，不在后台监听。跳过隐藏项、Android/data、Android/obb，不读取微信聊天数据库。按可用的创建和修改时间排序，并非聊天消息接收时间。每次先列 300 项，最多显示 3000 项，可搜索缩小范围。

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
javac -encoding UTF-8 -d tests Calc.java Test.java Recent.java RecentTest.java
java -ea -cp tests local.storagelite.Test
java -ea -cp tests local.storagelite.RecentTest
./build.ps1
~~~

输出 StorageLite.apk。脚本使用本机 Android 调试密钥签名，自行构建的包可能无法直接覆盖已安装版本。请妥善保管签名密钥。

lib 中的 api、aidl、provider 和 shared JAR 来自 [Shizuku API](https://github.com/RikkaApps/Shizuku-API) 13.1.5 在 Maven Central 发布的 AAR 内的 classes.jar，适用 [MIT 许可证](LICENSE-Shizuku)。
