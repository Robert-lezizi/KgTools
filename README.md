# 科工助手（KgTools）

面向科工在校学生的轻量 Android 工具 App。

- 应用名称：科工助手
- 包名：`com.mchx.kgtools`
- 当前版本：1.3.1（versionCode 15）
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
- 「班级」页展示本班所有寝室当天的查寝分数排行，多线程并发拉取并缓存 10 分钟。
- 每张卡片显示：房间号、楼栋楼层、人数、寝室长、上午分、下午分、扣分明细，本人寝室带「我的寝室」标记。
- 点卡片展开/收起寝室成员，按当天平均分从高到低排序，没记录的寝室排最后。
- 支持下拉刷新，底部单独列出走读名单。

### 4. 今日课表
- 「我的 → 校园服务 → 课程表」进入，展示所选日期的课程，按节次排列，每张卡片显示课程名与任课教师。
- 顶部左右箭头可按天翻动，只能往前翻、不能翻到未来；周末显示「周末没有课，好好休息」。
- 日期、星期、所属学期和第几周由校历推算，不依赖手机时间格式设置。
- 覆盖多种状态：正常有课 / 无课、周末、学期未开始、假期中、学期已结束、校历未开放、未识别班级、查不到学期信息、接口异常（可下拉重试）。
- 支持下拉刷新。
- **已知限制**：部分班级的排课数据服务端尚未覆盖，此时页面显示「今天没有课」并附说明，不是 App 的问题。

### 5. 校历
- 「我的 → 校园服务 → 校历」进入，顶部状态卡显示学期名称、**第几周 / 共几周**、学期起止日期和本周区间。
- 两个倒计时：学期进行中显示**距离本学期结束还有多少天**，以及**下学期开学日期与剩余天数**；学期未开始 / 假期中 / 已结束时分别显示对应倒计时文案。
- **学期周网格**：按周分行、周一到周日分列，每格显示日期，工作日与今天用不同颜色标出，网格按校历数据动态生成。
- 支持切换学期查看历史校历，切换只影响校历页。

### 6. 通讯录
- 「我的 → 校园服务 → 通讯录」进入，默认展示全校教师，按部门分组，组头显示部门名和人数。
- 每位联系人显示姓氏头像、姓名、职务 / 班级、电话，点整行即可复制号码。
- 搜索框支持同时搜索教师（本地即时过滤）与学生（服务端模糊搜索），带输入防抖和请求竞态保护，连续输入时只显示最新结果。
- 学生搜索需输入关键字，默认不展示全校学生名单；部门分组可折叠 / 展开。

### 7. 自动登录
- Token 与账号密码使用 `EncryptedSharedPreferences`（AES256-GCM）加密持久化。
- Token 过期前自动用保存的账号密码重新登录；接口返回登录失效时也会自动重登一次再重试请求。
- 重登失败会推送一条「登录状态已失效」提醒，引导重新登录。

## 构建

环境要求：

- JDK 17
- Android SDK Platform 36
- Gradle 8.14.3（AGP 8.13.2、Kotlin 2.4.21，仓库自带 wrapper）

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
├── KgApp.kt                  Application 入口
├── data/
│   ├── Models.kt             数据模型与查寝记录解析
│   ├── SchoolModels.kt       学期 / 校历 / 排课 / 通讯录数据模型
│   ├── Prefs.kt              加密本地存储
│   ├── Jwt.kt                解析 JWT 过期时间
│   ├── KgApi.kt              网络接口封装
│   ├── SessionManager.kt     Token 缓存与自动重登
│   ├── Repository.kt         业务聚合（楼栋房间聚合、班级过滤）
│   ├── SchoolRepository.kt   课表状态、校历网格、通讯录分组与搜索
│   └── NullSafeTypeAdapterFactory.kt  Gson 空值兜底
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
│   ├── UpdateCenter.kt       应用内更新检查、下载与安装界面逻辑
│   ├── AboutActivity.kt      关于页
│   ├── dorm/DormFragment.kt
│   ├── klass/ClassFragment.kt
│   ├── leave/LeaveFragment.kt + LeaveAdapter.kt
│   ├── school/ScheduleActivity.kt   今日课表
│   ├── school/CalendarActivity.kt   校历（学期周网格 + 学期切换）
│   ├── school/ContactsActivity.kt   通讯录（部门分组 + 搜索）
│   └── profile/ProfileFragment.kt
└── util/
    ├── Fmt.kt                日期、分数、自然排序
    ├── Dates.kt              年月日与教学周、星期换算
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

## 开源致谢

- 安卓应用内更新参考：[IAmKings/ReleaseKite](https://github.com/IAmKings/ReleaseKite)

## 免责声明

- 本项目为个人学习 Android 开发的练习作品，与学校官方无任何关联，不代表学校立场。
- **本项目的所有数据与接口均来自学校官方移动端**，项目本身不生产、不存储、不上传任何数据到第三方服务器，仅用于查询**使用者本人**的查寝、请假等信息。
- 请勿将本项目用于批量查询他人信息、爬取数据或其他违反学校规定及法律法规的用途。
- **因使用本工具所产生的一切违法行为及相应法律责任，均由使用者本人承担，与作者无关。**
- 使用本项目产生的任何后果由使用者自行承担，作者不提供任何形式的担保。
- 如有侵权，请联系删除。

## License

本项目采用 [MIT](LICENSE) 开源
