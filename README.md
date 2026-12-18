# 晨间定时 · Morning Launch

一个独立在 Android 设备上运行的定时启动工具。早、晚两条任务均可设固定时间或随机时段，到点只打开钉钉，不点击、不读取内容、不连接网络。设置后不需要电脑或常驻 ADB。

## 使用

1. 从 Releases 下载安装包，在平板打开「晨间定时」。
2. 为此应用授予 Android 的「闹钟和提醒」权限和「在其他应用上层显示」权限。后者用于让系统允许后台启动界面；本应用不绘制悬浮窗。
3. 先点「45 秒后测试打开钉钉」，在倒计时内息屏，确认钉钉能到前台。测试不会开启每日定时。
4. 点「启用每日定时」。可分别编辑早上和傍晚的固定时间或随机范围，页面显示下一次启动时间；点「关闭定时和测试」可取消。

## 规则

- 默认时区为北京时间。默认早间从 08:30 到 08:49（20 个整分钟），傍晚从 18:30 到 18:59（30 个整分钟）。
- 随机模式下两个时段独立抽取，同一时段相邻两天不重复；固定模式每天在选定时间执行。错过对应窗口，不补开。
- 设备必须开机。息屏后由设备的屏幕超时设置负责，不更改系统的息屏时长。
- 遇到 PIN、密码或图案保护的锁屏时，应用不尝试解锁。不同厂商对后台启动的限制不同，建议先做一次息屏测试。
- 需要 Android 9 或以上，已在荣耀 Android 14 平板验证息屏启动。具体权限入口和行为依机型而异。

## 构建与测试

在 Linux 准备 Java 21、`zip`、`openssl` 和 Android SDK 工具。把 Android Build Tools 34.0.0 放在 `toolchain/build/android-14/`，API 34 Android SDK（ext12）放在 `toolchain/platform/android-34-ext12/`，并将 Eclipse ECJ 3.40.0 保存为 `toolchain/ecj.jar`。运行：

```sh
bash build.sh
mkdir -p out/test
java -jar toolchain/ecj.jar -8 -d out/test \
  src/com/rizetngan/morninglaunch/Planner.java tests/PlannerTest.java
java -cp out/test com.rizetngan.morninglaunch.PlannerTest
```

产物为 `out/MorningLaunch.apk`。首次构建生成本地签名，不会提交密钥。自行签名的版本不能覆盖由另一签名安装的版本。
