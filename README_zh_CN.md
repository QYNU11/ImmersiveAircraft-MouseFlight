# 沉浸式飞机 · 鼠标飞行分支

> **非官方分支**，基于 Luke100000 的 [Immersive Aircraft](https://github.com/Luke100000/ImmersiveAircraft)
> 与 Gaijin Entertainment 无关，"战争雷霆风格"仅为描述性说法，不代表任何官方关联或授权
> 本项目使用AI编写

在沉浸式飞机的固定翼飞机上实现了**战争雷霆式鼠标飞行**、**飞控 HUD** 与**加力（WEP）**
**全部为可选功能且默认关闭**——关掉鼠标飞行后，行为与沉浸式飞机原版几乎完全一致（除了油门）

English: [README.md](README.md)

---

## 环境

| | |
|:--|---|
| Minecraft | 1.20.1 |
| 加载器 | Fabric Loader 或 Forge 47.x |
| Cloth Config API | 可选，装了有游戏内配置界面 |
| ModMenu | 可选，仅 Fabric，作用同上 |

## 分支新增功能

### 1. 鼠标飞行（仅固定翼飞机）

准星是一个世界空间点，由鼠标转动。**飞机和相机各自独立地追它**——飞机走一阶比例控制，
相机走指数阻尼。相机的位置是**从载具出发**沿视线后退，所以飞机永远在画面中心，而机头
会略微落后于准星。

- **第三人称**：相机追准星，地平线保持水平（不叠 roll）

  ![TPP0](images/TPP0.jpg)

- **第一人称**：相机锁定机头视角，和战争雷霆座舱差不多

- ![FPP](images/FPP.jpg)

- 键盘 A/D/W/S **与鼠标叠加**舵位，且键盘的舵位权重**大于鼠标**——键盘控制可以强压鼠标控制

- **可以完整筋斗**：准星俯仰不设限（容易头晕）

### 2. 拟战争雷霆飞控 HUD

位于屏幕左上角（不可调位置），刷新率24 Hz，使用JetBrains Mono 字体。
可显示：THR（节流阀）,SPD（指示空速）,ALT（海拔高度/Y轴）,RALT（雷达高度/离地高度）

![HUD](images/HUD.jpg)


### 3. 加力（WEP）

节流阀可以短暂冲到110%，受"剩余加力时长"限制。**只有 THR > 100 时才消耗，与具体
数值无关**；加力逻辑与战争雷霆一致（松开油门不冷却。加力耗尽后节流阀强制回到 100% 并进入冷却，冷却期间节流阀上限 100%。
下机或载具被摧毁会重置两个计时）

时长与冷却都可配（`wepDurationSeconds`、`wepCooldownSeconds`）。默认加力时间1分钟，冷却时间3分钟；加力最高可以带来20%发动机功率提升

### 4. Forge 端配置界面

IA原版只有 Fabric 的 `ModMenuApi`。本分支在模组构造期注册了 `ConfigScreenHandler` 扩展点，
所以 Forge 的模组列表里也有 Config 按钮。另外加了一个与加载器无关的按键（`]`），Forge 与 Fabric 都能
用它打开配置界面——界面本身仍由 Cloth Config 提供，没装时按键只会提示去改 `config/immersive_aircraft.json`。

### 5. 更细的油门

油门步长 0.025/tick（上游 0.1）——0→100% 约 2 秒，而不是 0.5 秒；油门可以停在任意值了
**注意**精细油门控制始终启用，与鼠标飞行启用与否无关，这是默认配置下唯一与IA原版不同的地方

---

## 与上游原版IA的关系

这是 Immersive Aircraft（GPL-3.0-only）的**衍生作品**。具体来说：

- **`modid` 未改**（仍是 `immersive_aircraft`），所以**兼容IA的附属载具模组**，但是**不可以与原版IA一起安装**
- 所有改动都是**增量**。上游的键盘操控路径未修改；鼠标飞行是一条独立分支，
  只对 `AirplaneEntity` 的子类、只在空中、且只在配置开启时生效。
- 直接继承 `VehicleEntity` / `AircraftEntity` 的附属载具**不受影响**
  （`supportsMouseControl()` 默认 `false`）。
- 继承 `AirplaneEntity` 但重写了 `updateController()` 且不调 `super` 的载具会被识别出来
  （`isMouseControlLive()`），相机与键盘自动交还原版。

逐条改动的技术说明见 [docs/鼠标飞行_改动说明.md](docs/鼠标飞行_改动说明.md)，英文改动记录见 [docs/CHANGELOG.md](docs/CHANGELOG.md)。

## 设计参考

两个项目都**没有复制代码**，只在架构上参考。

- **卓越前线（Superb Warfare）**——服务端权威的载具模组，机体姿态用四元数表达。
  参考了它如何把"权威姿态"与"相机"分离，以及骨骼相机的座舱视角做法。
- **[MouseFlightUnity](https://github.com/brihernandez/MouseFlight)**（MIT，© 2018 Brian Hernandez）——
  仿战争雷霆相机结构直接来自这里：`MouseAim` 被鼠标直接旋转、`CamRig` 阻尼看向它、飞机朝同一个
  瞄准点飞。两张准星贴图也来自这个项目。

## 第三方资源

| 资源 | 来源 | 许可证 |
|---|---|---|
| `textures/gui/ccip.png` | MouseFlightUnity（`Assets/MouseFlight/Demo/UI/Crosshair.png`） | MIT，© 2018 Brian Hernandez |
| `textures/gui/mouse_crosshair.png` | MouseFlightUnity（`MouseCrosshair.png`） | MIT，© 2018 Brian Hernandez |
| `font/wt_hud.ttf` | JetBrains Mono NL Regular | SIL OFL 1.1，© 2020 The JetBrains Mono Project Authors |

许可证文本：`LICENSE`（GPL-3.0）、`assets/immersive_aircraft/font/OFL.txt`（OFL）。

## 构建

```bash
export JAVA_HOME=/path/to/jdk17
./gradlew build
```

产物：

- `fabric/build/libs/immersive_aircraft-1.20.1-MouseFlight.jar`
- `forge/build/libs/immersive_aircraft-1.20.1-MouseFlight.jar`

## 许可证

**GPL-3.0-only**，与上游一致。任何形式的分发都必须附带对应源码。见 [LICENSE](LICENSE)。
