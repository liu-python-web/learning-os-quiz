# Learning OS Quiz · Flow Edition V2.0

## 基线与架构

基线是动效体验 APK 的源码 `35289b3ae64aac1d8edd28034f25a1d1add992d9`，不是旧 Web 壳。启动入口为 MainActivity → Jetpack Compose → ShirohaAppShell；公式有独立的局部原生/富文本渲染路径。Android 安装包解包时仍能看到旧 Web 资产，是打包范围而非界面入口。原生题库、答题记录和数据恢复走 QuizRepository，不调用 JS 的 saveSilent()。

| 旧 Web 静态审计 | 结果及边界 |
| --- | --- |
| styles.css | 7,855 行，205,954 字节，gzip -9 32,763 字节 |
| 级联与样式 | 3 个 :root，100 个 box-shadow，28 个 backdrop-filter 声明，2,689 个 !important，89 个媒体规则；没有 will-change |
| 启动与底部 | CSS 有 1.05 s 视觉延迟，不等于启动耗时。174px 在普通移动页面被后续高优先级 118px + 底部安全区覆盖 |
| 保存与渲染 | saveSilent() 同步整体序列化；部分界面存在完整 DOM 重建和重复定义。不据此改写原生持久化 |

Web 资产从通用 source set 原样移到 web flavor 的 assets，运行时 URL 不变。旧 CSS、JS 和保存逻辑没有重写，避免在没有 Web 运行基线时改变级联和存储行为。若需要翻修 Web 版，先做保序拆分并验证产物等价，再按页面清理；不把减少 CSS 行数当作 Android 性能提升。

## 设计选择

- [Apple：Designing Fluid Interfaces](https://developer.apple.com/videos/play/wwdc2018/803/) 与 [The Life of a Button](https://developer.apple.com/videos/play/wwdc2018/804/)：按下有视觉反馈，动作结束不阻塞新输入，不把业务点击绑到动画完成。
- [Apple Motion](https://developer.apple.com/design/human-interface-guidelines/motion)、[Material 3 Motion](https://m3.material.io/styles/motion/overview/how-it-works)：主界面只淡入一个当前视图，不重复绘制两个活页面；工具型默认不过冲。
- [小米 HyperOS](https://hyperos.mi.com/)、[OPPO ColorOS](https://www.oppo.com/en/newsroom/stories/oppo-coloros-15-launch-smooth/) 与 [vivo OriginOS](https://www.vivo.com/au/originos/)：借用稳定背景和连续状态的思路，不复制系统动画或厂商测试数字。
- [微信读书](https://apps.apple.com/cn/app/id952059546) 与 [Duolingo](https://blog.duolingo.com/streak-milestone-design-animation/)：阅读时减少装饰，庆祝效果留给真正的阶段成果。

### 原生设计规则

| 层级 | 规则 |
| --- | --- |
| 首页 | 今日已保存记录、继续上次操作、待复习、常用题库；其他入口仍保留 |
| 圆角、间距 | 4dp 基线；页面 inset 20dp、外容器 20dp、组距 8dp、同心内圆角 12dp、列表入口 16dp；原有交互热区不因视觉缩放而缩小 |
| 阅读排版 | 系统无衬线与设备中文回退；题干默认 17/27sp，解析 16/25sp，进度 12/18sp、等宽数字；用户原字号档位继续可用 |
| 动效·简洁 | 无装饰性过渡、缩放；选中、展开依然立即更新 |
| 动效·标准 | 主标签 160ms、4dp 与轻微淡入；按压轻缩到 98.5%，无弹跳 |
| 动效·沉浸 | 主标签 210ms、6dp，按压轻缩到 97.5%；不启用全屏实时模糊或共享元素 |
| 关闭动画 | 系统关闭或省电使 Android 动画器停用时，新动效不作位移和缩放 |
| 墙纸与公式 | 背景留在导航外，前景对比度单独处理；不对答题区、局部公式或背景做页面过渡 |

启动仅保留系统开屏；删除原生旧版仅在 Shiroha 模式触发的 1.45 s 附加计时。已为同步恢复增加 `Flow:restoreLocalData` trace 标记，但不在未验证恢复顺序和异常路径之前并行化磁盘数据恢复。

## 验收、签名与回退

- 自动测试覆盖实际 APK 变体使用的 Compose 路由和已有导入、练习、记录回归。Robolectric 不等于真机，不用于宣称 60/120fps。
- 在同一 Android 配置用基线/候选执行冷、热、回前台以及导航场景。报告环境、P50/P95、jank 定义、重复次数和原始数据。设备采样时须区分合成题与个人库，不共享设备账号和题库。
- 保留参考版包名 `com.learningos.quiz.debug.features.motion`。构建验签与覆盖安装是两件事：仅证书指纹一致才能覆盖升级。证书不一致时请保留旧版，不卸载；候选可在没有该包的设备/独立环境上安装。历史学习数据不做迁移或清除。
