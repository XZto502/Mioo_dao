# 喵岛维护入口

业务源码位于 `app/src/main/java/com/mioo/dao`。以浏览一个串为例，网络接口在 `data/api/XdApiService.kt`，数据获取和缓存策略从 `data/repository/ThreadRepository.kt` 查起，分页和恢复状态在 `ui/screens/thread/ThreadViewModel.kt`，列表呈现与手势在同目录的 `ThreadScreen.kt`。版面首页对应 ForumRepository、ForumViewModel 和 forum 目录。收藏订阅从 FeedRepository 查起，更新选择从 UpdateRepository 查起。

设置持久化从 `data/local/SettingsDataStore.kt` 查起，阅读进度查 ProgressDao 和 ReadingProgressRepository，数据库版本与迁移查 AppDatabase。返回时页面的生命周期还受 `ui/navigation/NavGraph.kt` 管理。

## 阅读模式与续读

普通串页用 `thread_progress` 保存楼号、服务端页码和列表像素偏移。Room 19 新增 `reader_progress`，有记录的串默认打开阅读模式。阅读器按楼号和楼内字符位置重新分页，并单独记住是否只看 PO。历史页优先显示阅读器的服务端页码。指定楼层、第一条未读和最新回复等明确的跳转目标优先于普通续读。

顶部「串页」按论坛分页。底部「阅读页」按当前屏幕和字号排版，分母是已连续排出的阅读页数，末尾的「+」表示后面还有未排版的串页。每个串页从独立的阅读页开始，避免重进时前一页的长度影响本页换行。Room 20 在 `reader_progress` 里保留本机排版参数标识和各串页的阅读页数。进度条和页脚共用这份计数。换设备、改字号或从旧版升级后，仍按楼号和字符恢复，计数根据新排版重新建立。

回归时从历史连续重进同一长串，确认同一楼内首行和阅读页码稳定。拖动进度条回到之前读过、当前未加载的页，再往前翻一页。切换字号后检查原字符仍在页内，后台预加载和隐藏的普通列表不能覆盖阅读位置。

从板块进入长串，翻到同一楼的后半段，用系统返回、侧边手势或左上角箭头回板块。再次点这串或从历史打开，应直接回到原文附近。正文中部横滑仍翻页。点正文中央，选择「退出阅读模式」后应回到对应楼层，再次进串使用普通列表。切换只看 PO 后重复检查，PO 页码不能替换普通列表的页码。

## 长图查看

`ImageViewer.kt` 按原图宽高比计算长图的铺宽倍率和顶部位置。缩略图换成原图时重新计算，用户已拖动或缩放时只校正边界。`ViewerStripDecoder.kt` 只接管超过常规解码尺寸的长静态图，复用 Coil 的图片源分段解码。每段最多 2048 × 2048 像素，整图最多 32 段、合计 8 × 1024 × 1024 像素，超出时按 2 的幂次采样。

回归样本为 No.69949923 的 592 × 10000 PNG。用 1080 × 2400 竖屏打开，检查原图加载后从顶部铺满宽度、文字可读。滑过分段交界直到最后一行，双击放大和还原，再关闭重开。普通照片仍应完整居中，动图仍应播放。

## 三个容易退化的行为

- **退出后立即滑动首页。** 隐藏页的释放与首页滑动会争用主线程。提交 `1e6fae9` 将清理延后到滚动间隙。修改导航时，从长串返回后立即甩动列表，再等待静止，分别检查滑动长帧和页面最终释放。
- **冷启动首屏。** 分阶段填充视口可以减少首次布局的工作，但内容尚未就绪时测量可能错过真正的首屏。参见 `adc0f41`、`2c66e2e` 和 InitialListViewportTest。验证时分别记录 Activity 显示和第一张有串号的卡片出现的时间。
- **列表边缘与横纵手势。** `6be0cf7` 移除了竞争的边缘拉伸，`715bc03` 修正纵向滚动后横滑分页的仲裁。修改前后都要滑到列表边缘，再反向接住惯性滚动，并在停止后横滑切页。

## 喵岛真机回归

仓库已有 `benchmark/src/main/java/com/mioo/dao/benchmark/StartupAndScrollBenchmark.kt`，涵盖冷启动、首页连续滑动、慢拖后连续快滑并反向打断、串详情阅读、返回首页立即滑动，目标包为 **com.mioo.dao**。请在专用测试设备运行该模块。保有用户正式安装的手机上，日常测试使用独立 beta。

以改动前的喵岛测试版为基线。在同一设备上，分别用改动前后的构建打开相同版面或同一长串，记录提交号、串号及实际刷新率。测试冷启首滑、连续快滑、慢拖、反向打断、打开详情再返回。

在有正式版的手机上运行五项 Macrobenchmark 时，分别构建 `:app:assembleBeta` 和 `:benchmark:assembleBenchmarkRelease`，核对并安装 beta APK 和测试 APK。用以下命令显式指定目标包和测试类（PowerShell 中 `$adb` 为 adb 路径，`$serial` 为设备序列号）：

```powershell
& $adb -s $serial shell am instrument -w -e class com.mioo.dao.benchmark.StartupAndScrollBenchmark -e miooTargetPackage com.mioo.dao.beta com.mioo.dao.benchmark/androidx.test.runner.AndroidJUnitRunner
```

确认卡片已加载后，在每个滑动场景前执行 `dumpsys gfxinfo com.mioo.dao.beta reset`，结束后保存 `dumpsys gfxinfo com.mioo.dao.beta framestats`。按场景记录有效帧数、卡顿率、超时帧及 P50/P90/P95/P99。零帧或离开目标页面的轮次作废。验证惯性滑动手感时，另记相同手势松手后的位移和停稳时间。
