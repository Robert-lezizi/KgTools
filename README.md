# 科工助手（KgTools）

面向湖南科工在校学生的轻量 Android 工具 App。

- 应用名称：科工助手
- 包名：`com.mchx.kgtools`
- 当前版本：1.1.2（versionCode 10）
- 最低系统：Android 7.0（API 24）
- 技术栈：Kotlin + XML/ViewBinding + OkHttp + Gson + WorkManager + AlarmManager

## 下载

在 [Releases](https://github.com/Robert-lezizi/KgTools/releases) 页面下载最新版 APK 安装即可。

## 功能

### 1. 查寝结果
- 默认每天 **10:10** 拉取上午查寝结果、**16:10** 拉取下午查寝结果，两个时间均可在「我的」中自行修改。
- 通过系统通知推送，**通知标题直接显示分数**（如「查寝上午 · 18分」），展开可看扣分明细与检查人。
- 记录尚未生成时自动重试（15 分钟一次，最长约 3 小时）；AlarmManager 之外另有 WorkManager 备份任务和每小时兜底检查，避免闹钟被系统拦截后漏推。
- 同一天同一时段只推送一次，避免重复打扰。

### 2. 请假统计
- 只查询本人所在班级，展示当日请假人数与请假名单（姓名、学号、审核状态、外出/校内、起止时间）。
- 支持查看昨天及更早的记录（不能选择未来日期）。

### 3. 全班寝室分数
- 「班级」页展示本班所有寝室当天的查寝分数排行，8 线程并发拉取并缓存 10 分钟。
- 每张卡片显示：房间号、楼栋楼层、人数、寝室长、上午分、下午分、扣分明细，本人寝室带「我的寝室」标记。
- 点卡片展开/收起寝室成员，按当天平均分从高到低排序，没记录的寝室排最后。
- 支持前一天 / 后一天切换和下拉刷新，底部单独列出走读名单。

### 4. 自动登录
- Token 与账号密码使用 `EncryptedSharedPreferences`（AES256-GCM）加密持久化。
- Token 过期前自动用保存的账号密码重新登录；接口返回登录失效时也会自动重登一次再重试请求。
- 重登失败会推送一条「登录状态已失效」提醒，引导重新登录。

## 构建

环境要求：

- JDK 17
- Android SDK Platform 34、Build-Tools 34.0.0
- Gradle 8.5（AGP 8.2.2，仓库自带 wrapper）

```bash
# 在 local.properties 中配置 SDK 路径（该文件不入库）
# sdk.dir=/path/to/android-sdk

./gradlew assembleRelease
```

产物路径：`app/build/outputs/apk/release/app-release.apk`

### Release 签名

签名文件与密码保存在作者本机的 `local.properties` 与 `keystore/` 中，**均不入库**。Clone 本仓库后不带签名文件也能直接构建，此时 release 包自动退回 debug 签名；如需用自己的签名发版，在 `local.properties` 中配置：

```properties
RELEASE_STORE_FILE=../keystore/你的签名.jks
RELEASE_STORE_PASSWORD=你的密码
RELEASE_KEY_ALIAS=你的别名
RELEASE_KEY_PASSWORD=你的密码
```

## 目录结构

```
app/src/main/java/com/mchx/kgtools/
├── KgApp.kt                  Application，创建通知渠道
├── data/
│   ├── Models.kt             数据模型与查寝记录解析
│   ├── Prefs.kt              加密本地存储
│   ├── Jwt.kt                解析 JWT 过期时间
│   ├── KgApi.kt              网络接口封装
│   ├── SessionManager.kt     Token 缓存与自动重登
│   ├── Repository.kt         业务聚合（楼栋房间聚合、班级过滤）
│   ├── NullSafeTypeAdapterFactory.kt  Gson 空值兜底
│   └── UpdateChecker.kt      版本检测与语义化版本比较
├── work/
│   ├── Notifier.kt           查寝成绩通知 / 登录失效通知
│   ├── Scheduler.kt          自定义时间的精确闹钟 + 备份任务 + 每小时兜底
│   ├── DormCheckWorker.kt    后台拉取并推送
│   ├── AlarmReceiver.kt      闹钟触发
│   └── BootReceiver.kt       开机 / 更新时间后重建闹钟
├── ui/
│   ├── SplashActivity.kt
│   ├── LoginActivity.kt
│   ├── SetupActivity.kt
│   ├── MainActivity.kt
│   ├── UpdatePrompt.kt       提示弹窗
│   ├── AboutActivity.kt      关于页
│   ├── dorm/DormFragment.kt
│   ├── klass/ClassFragment.kt
│   ├── leave/LeaveFragment.kt + LeaveAdapter.kt
│   └── profile/ProfileFragment.kt
└── util/
    ├── Fmt.kt                日期、分数、自然排序
    └── KeepAlive.kt          系统设置页跳转
```

## 使用提示

1. 首次启动请允许**通知权限**（Android 13+）。
2. 在「我的 → 通知权限 / 精确闹钟」中确认两项均已开启。
3. 国产 ROM 请在系统设置中允许「自启动 / 后台活动」，并把 App 加入电池优化白名单，否则定时通知可能被系统延迟。
4. 修改通知时间后点「确定」会立刻重排闹钟。

## 隐私

- 所有数据均来自学校官方移动端接口，仅用于查询**使用者本人**的查寝、请假等信息。
- 账号、密码、Token 只保存在本机加密存储中，不上传任何第三方服务器。
- 卸载 App 或「退出登录」会清除全部本地登录信息。

## 免责声明

- 本项目为个人学习 Android 开发的练习作品，与学校官方无任何关联，不代表学校立场。
- **本项目的所有数据与接口均来自学校官方移动端**，项目本身不生产、不存储、不上传任何数据到第三方服务器，仅用于查询**使用者本人**的查寝、请假等信息。
- 请勿将本项目用于批量查询他人信息、爬取数据或其他违反学校规定及法律法规的用途。
- **因使用本工具所产生的一切违法行为及相应法律责任，均由使用者本人承担，与作者无关。**
- 使用本项目产生的任何后果由使用者自行承担，作者不提供任何形式的担保。
- 如有侵权，请联系删除。

## License

[MIT](LICENSE)
