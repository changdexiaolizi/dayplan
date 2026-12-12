# 日程管理（dayplan）

小米手机上用的单人日程 App：左边一页「默认」管今天，右边一页「数据」按 2 小时一格记录这一阶段干了什么，左右滑动切换。

源码在 GitHub，APK 由 GitHub Actions 自动构建；**签名证书固定**，以后每个版本都能直接覆盖安装，不用卸载、数据不丢。

## 两个页面

**默认**

- 一个大按钮：开始今天 / 结束今天。结束会弹出确认，记录都保留。
- 季节：按日期自动算。
- 天气：open-meteo，免 API key。第一次打开在「设置 → 城市」里输一次城市名，之后自动取当前天气、最高最低温、降水概率。
- 穿衣：按体感温度和降水/风给一句话建议。
- 卫生：洗漱打卡。
- 喝水 · 早餐：喝水杯数加减、早餐勾选。
- 今天的安排：上午 / 下午 / 晚上三段，默认是
  - 上午：简单思考、浏览科技新闻
  - 下午：刷手机、浏览娱乐新闻
  - 晚上：散步、读毛泽东相关文章
  可以打勾、长按删除、点「+ 添加」加自己的一条。

**数据**

- 只有点了「开始今天」才会生成时间线，从开始时间起每 2 小时一格，竖着排成一列。
- 每格到点弹一次通知，提醒你写「这一阶段干了什么」；没写的格子点开也能补。
- 顶部显示今天记录了几格、下一格什么时候；下方保留最近几天的记录。

## 提醒

| 提醒 | 什么时候 | 做什么 |
| --- | --- | --- |
| 每天早上 | 默认 8:30，可在设置里改时间或关掉 | 提醒过一遍季节/天气/穿衣/卫生/喝水早餐/安排今天 |
| 每两小时 | 点「开始今天」之后，2、4、6… 小时 | 提醒写这一阶段的总结 |

点通知会直接跳到对应页面。

## 声音

开始今天后自动播放，可在按钮下方的 `♪` 里换：

- 内置白噪音：雨声 / 风扇 / 海浪 / 溪流（本地生成，无版权问题）
- 我的音乐：从手机里选一个音频文件，授予读取权限后会一直记住

音量会浅浅淡入，不会一下吓到人。通知栏里可以随时关掉声音。

## 小米手机上的必要设置

Android 和 MIUI 会限制后台，想让提醒在锁屏时也准：

1. 设置 → 应用管理 → 日程管理 → **自启动** 打开
2. 同一页的 **省电策略** 改成「无限制」
3. 允许通知；Android 13 以上会要一次通知权限
4. 首次启动会申请「闹钟和提醒」权限，允许后两小时提醒才是精确的

## 安装

到仓库的 **Releases** 下载最新的 `.apk`，点开安装（可能要允许「安装未知应用」）。

升级时直接装新版本即可覆盖，数据保留。

## 签名（重要）

仓库使用固定的 keystore（不提交进仓库，存在 Actions secrets 里）：

- `KEYSTORE_B64`：keystore 的 base64
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

换电脑或换仓库时，把这 4 个 secrets 填回去，签名就还是同一个。

## 构建

推送到 `main` 或手动点 Actions 里的 workflow：

```bash
git push
```

CI 用 Java 17 + AGP 8.5.2 + Gradle 8.7 编译 `assembleRelease`，产出 `app/build/outputs/apk/release/app-release.apk`，并自动建一个 `v1.0.<run>` 的 Release。

本地构建（需要 Android SDK 34）：

```bash
KEYSTORE_FILE=/path/keystore.jks \
KEYSTORE_PASSWORD=... KEY_ALIAS=... KEY_PASSWORD=... \
gradle assembleRelease
```

## 代码结构

```
app/src/main/java/com/dayplan/app/
  MainActivity.kt   顶栏、两页滑动、通知跳转、选本地音乐
  DefaultPage.kt    默认页
  DataPage.kt       数据页时间线
  Store.kt          设置 + 当天数据（SharedPreferences/JSON）
  Weather.kt        天气、城市搜索、季节、穿衣规则
  Reminders.kt      8:30 提醒 + 每 2 小时提醒（AlarmManager）
  AlarmReceiver.kt  到点广播、开机恢复
  SoundService.kt   白噪音 / 本地音乐前台服务
  SettingsSheet.kt  设置面板、声音选择
  Ui.kt             配色、卡片、小工具
tools/make_noise.py 生成内置白噪音 wav
```
