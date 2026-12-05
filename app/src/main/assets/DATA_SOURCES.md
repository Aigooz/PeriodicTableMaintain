# 元素基础数据来源与使用边界

生成日期：2026-11-28  
交付文件：`app/src/main/assets/elements_base.json`  
覆盖范围：原子序数 1–118，共 **118** 条；不包含 119–127 的临时占位/超重元素条目。

## 数据来源

| 来源 | 用途 | 链接或位置 | 说明 |
|---|---|---|---|
| Periodic Table Pro APK（`periodic-pro.apk`） | 中英文名称、元素符号、分类 | `REA_ARTIFACT/aapt2-resources.txt`（只读解析）+ `d1.c` 中的静态数组（只读解析） | 中文名称取自 `array/element_name` 的 `zh-rCN` 数组前 118 项；英文名称取自 APK 默认英文数组前 118 项；符号和分类取自 `d1.c` 静态清单。117、118 号中文资源中的“石田”“气奥”按官方汉字分别规范为“鿬”“鿫”。 |
| CIAAW, *Standard Atomic Weights 2024* | `atomicMass` | <https://www.ciaaw.org/atomic-weights.htm> | 2024 年标准原子量；区间值和括号中的不确定度按 CIAAW 原样保留。43、61、84–89、93–118 共 **34** 个元素未给出标准原子量，统一留空字符串，并在 `atomicMassStatus` 标为 `notAssigned`。 |
| PubChem PUG REST Periodic Table | 电子排布、电负性、熔点、沸点、密度、发现年、标注标准状态 | <https://pubchem.ncbi.nlm.nih.gov/rest/pug/periodictable/JSON> | 数值为 PubChem 周期表接口的公开汇总值；电子排布中保留上游的 `(calculated)` / `(predicted)` 限定词。 |

## 字段约定

- `atomicMass`：字符串。标准值保留括号不确定度，例如 `4.002602(2)`；区间值如 `[1.00784, 1.00811]`；无 CIAAW 标准值时为空字符串。
- `atomicMassStatus`：`standard`（单一标准值）、`interval`（区间标准值）或 `notAssigned`（无标准值）。
- `atomicMassRange`：区间标准值对应的 `[下限, 上限]` 数字数组；其他情况为 `null`。
- `category`：只使用工程枚举 ID：`ALKALI_METAL`、`ALKALINE_EARTH_METAL`、`TRANSITION_METAL`、`POST_TRANSITION_METAL`、`METALLOID`、`REACTIVE_NONMETAL`、`NOBLE_GAS`、`LANTHANIDE`、`ACTINIDE`、`UNKNOWN`。其中 APK 的 `G`（other nonmetals）和 `H`（halogens）统一映射为 `REACTIVE_NONMETAL`。
- `period`：按原子序数分段：1–2→1，3–10→2，11–18→3，19–36→4，37–54→5，55–86→6，87–118→7。
- `group`：普通主族和过渡金属使用 1–18；57–71 与 89–103 的 f 区元素为 `null`，并通过 `fBlockSeries` 区分镧系/锕系。这样不在缺少统一定义时强行给所有 f 区元素指定第 3 族。
- `block`：按周期表版面位置取值；57–71 和 89–103 统一记为 `f`。这是表格区块约定，不等同于“最后一个电子一定填入 f 轨道”：例如 La、Ac 的电子排布中可见 d 轨道占据。
- `density`：使用 `g/cm³`，仅保留 PubChem 原值；气体密度不是统一温度条件下的工程标准值。
- `meltingPoint` / `boilingPoint`：使用 `K`，不是摄氏度；空字符串表示 PubChem 未提供可靠值，绝不填 0 或猜测值。
- `electronegativity`：采用 PubChem 给出的 Pauling 标度值；空字符串表示上游无值。
- `discoveryYear`：PubChem 的 `Ancient` 在中文数据中规范为“古代”；其余保留四位年份。该字段是发现/首次分离的常用纪年，历史学界对部分元素仍有不同说法。
- `source`：单条记录的可读来源摘要；`sourceIds` 提供机器可读来源标识。物性数值的具体单位已写入值本身。
- `isRadioactive`：对 43、61、84–118 标为 `true`；这是基于已知同位素性质的保守标记。
- `isSynthetic`：对 43、61、93–118 标为 `true`；部分元素在自然界有痕量存在，因此该字段表示“通常由人工制得”，不是绝对“自然界完全不存在”。

## 完整性与异常值

自动核对结果：

- 记录数：**118**
- `atomicNumber`：**1–118 连续、唯一**
- 符号：**118 个唯一符号**，前 118 项与 APK 静态符号清单一致
- 必需字段：全部存在；`nameZh`、`nameEn`、`symbol`、`category`、`description`、`electronConfiguration`、`source` 非空
- 分类分布：ACTINIDE=15, ALKALINE_EARTH_METAL=6, ALKALI_METAL=6, LANTHANIDE=15, METALLOID=7, NOBLE_GAS=7, POST_TRANSITION_METAL=11, REACTIVE_NONMETAL=13, TRANSITION_METAL=38
- 原子量状态：standard=70，interval=14，notAssigned=34
- 缺失统计（留空，不伪造）：`atomicMass`=34，`density`=22，`meltingPoint`=16，`boilingPoint`=26，`electronegativity`=23
- 无标准原子量的元素：43, 61, 84, 85, 86, 87, 88, 89, 93, 94, 95, 96, 97, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 109, 110, 111, 112, 113, 114, 115, 116, 117, 118
- 物理性质异常处理：33 As 的上游值为熔点 1090 K、沸点 887 K，两者倒置且不符常压相变关系；该条的熔点和沸点统一留空，并在测试中禁止出现 `boilingPoint <= meltingPoint` 的成对数值。

## 已知风险与引用边界

1. **标准原子量不是同位素质量数。** 对没有稳定同位素或没有公认标准原子量的元素，`atomicMass` 刻意留空；不应把 PubChem 的推荐原子量或最长寿命同位素质量当作 CIAAW 标准值。
2. **物理性质并非同条件实验数据。** 密度随温度和物态变化很大；熔点/沸点通常按常压汇总，部分难熔、放射性和超重元素的值为估计或预测。PubChem 的字段混合了实验值、推荐值和理论值，不能用于精密工程计算。
3. **砷的升华问题。** PubChem 给出的砷熔点为 1090 K、沸点为 887 K，数值倒置，提示这里的“沸点”可能实际对应升华行为；维护版不展示这两个互相矛盾的字段，待专门热化学资料复核后再补值。
4. **预测电子排布。** 109–118 的电子排布包含 `(predicted)` 或 `(calculated)` 标记，代表理论值而非全部实验测定。
5. **名称与中文用字。** 前 116 个中文名基本沿用 APK 的 `zh-rCN` 数组；117、118 做过字形规范。APK 英文默认数组使用 `Aluminum`、`Sulfur`，本文档不擅自改成其他英语变体。不同地区的元素名称拼写可能不同。
6. **分类不是热力学定律。** 类金属、后过渡金属等边界分类在不同教材和数据库中可能不同；本文件优先保留 APK 的分类清单，以保证与维护版 UI 的历史展示一致。
7. **许可与再分发。** APK 仅作为本地迁移的只读名称/符号/分类来源；未复制 APK 的图片、远程配置、Firebase 参数、token 或百科摘要。CIAAW/IUPAC 与 PubChem 数据使用前应分别核对上游网站的引用与再分发条款。PubChem 不背书本应用，也不对数据适用性作保证。
8. **119–127 排除原因。** APK 数组中虽然存在 `Uue`–`Ubs` 等占位项，但它们不是已确认的 1–118 元素集合的一部分；本数据文件按 118 元素交付，避免把尚属假设的超重元素混入正式元素表。

## 复现与校验

生成过程只读取 APK 的文本资源、CIAAW 下载页、PubChem JSON 和工程源码；未修改 APK、`REA_ARTIFACT` 或任何解包目录。可用独立的 JSON 解析器检查根节点为数组，并核对：

1. 条数为 118，`atomicNumber` 为 `1..118`。
2. 所有元素的 `symbol` 唯一。
3. 所有 `category` 属于上文枚举；`period` 在 1–7；`group` 为 1–18 或 `null`。
4. 所有空白物理量保持空字符串，不能当作 0。

本文件描述的是当前可得公开数据的可追溯快照，不声称绝对无误；发现上游修订时应更新数据文件并重新生成统计。

## 扩展物性、晶格与图片

交付文件：

- `app/src/main/assets/elements_properties.json`
- `app/src/main/assets/elements_extended_properties.json`
- `app/src/main/assets/element_images.json`
- `app/src/main/assets/images/elements/001.webp` 至 `104.webp`

生成日期：2026-12-01。两个物性 JSON 均覆盖 118 个元素；扩展物性包含 60 个字段。字段的机器可读来源映射保存在各自 `metadata.fieldSources`，完整许可与固定快照信息保存在 `metadata.sources`。

| 来源 | 用途 | 边界 |
|---|---|---|
| Taha Ahmed, *Properties of the elements*（固定 CSV 快照） | NFPA 三象限、部分晶格/热学/丰度字段 | DOI `10.6084/m9.figshare.1295585.v1`；声明 CC BY 4.0。上游编译来源仍需单独核验。 |
| Mendeleev open element database | 熔化热、汽化热、摩尔热容、原子半径、磁化率、材料与部分丰度字段 | 仓库为 MIT；字段引用 CRC、Slater、Cordero 等上游材料，发布前仍需逐项核对数据权利。 |
| ASE elemental reference states | 晶系、部分晶格参数、轴比与基态磁矩 | LGPL 代码许可不当然覆盖参考表和上游数据表的再分发权。 |
| PubChem PUG REST | 代表性 PubChem CID | 记录可能混合政府数据与贡献者数据，发布前需复核记录级条款。 |
| NIST ASD v5.12 | 中性原子可见光区观测谱线 | 当前保留查询条件、波长和 DOI `10.18434/T4W30F`；离线再分发许可未确认。 |
| Wikimedia Commons / Images of Elements / Periodic-Table-JSON 图片索引 | 1–104 号元素样品图与逐图署名 | 逐图许可混合；完整作者、URL 和许可证见 `element_images.json`。 |

当前字段覆盖的主要边界：

- 晶系 `96/118`、结构类型 `96/118`、空间群 `94/118`、晶格参数 `87/118`、轴比 `38/118`。
- 熔化热 `75/118`、汽化热 `88/118`、比热容 `85/118`、热膨胀系数 `63/118`。
- NFPA 健康 `42/118`、燃烧 `30/118`、反应 `18/118`；特殊危害 `0/118`，因没有可追溯字段而保持空值。
- Debye 温度 `0/118`。现有候选来源不满足统一、可追溯和可再分发要求，因此不抄录未授权表格或凭常识估算。
- 105–118 号没有可核验的公开样品照片；`assetPath` 留空，UI 使用明确标注的原子示意图形。不得把通用超重元素占位图标当作实物照片。

晶胞 Canvas 是按晶系与结构原型生成的示意图，不表示真实原子坐标、键长、角度或实验晶胞尺寸。标准状态为气态/液态的元素可能展示来源明确给出的低温柔态参考结构，UI 会单独说明。H 的结构字符串为 `hexagonal lattice (source does not specify hcp)`，不得简化成“六方密堆积”。

<!-- isotope-authority:begin -->
## 同位素数据来源与使用边界

生成日期：2026-11-29
交付文件：`app/src/main/assets/isotopes_clean.json`、`app/src/main/assets/isotope_audit.json`、`ISOTOPE_AUDIT.md`。

### 权威来源

| 来源 | 用途 | 固定 SHA-256 | 许可 / 边界 |
| --- | --- | --- | --- |
| NUBASE2020（`nubase_4.mas20`） | 稳定集合与状态、质量及半衰期回退、自旋回退 | `1585a5eea86c5e17e90307c7e6e786d060049c4039e392a261ff6db977df9859` | CC BY 3.0；引用 Kondev et al., Chin. Phys. C 45, 030001 (2021), DOI 10.1088/1674-1137/abddae |
| NUBASE2020 稳定地面态摘录 | 253 条稳定核素的确定性审计清单 | `34bd6a5bcc97704642b61c3c318d73d4614731446b4851f54c750b92420981a0` | 继承 NUBASE 的署名义务 |
| IAEA Nuclear Data Services / NuDat ground states | 优先质量、半衰期数值与单位、地面态身份 | `8aee5dc431af1e35fcb49746387b83e927b3c300e7787defbda621a08212c795` | 本地快照未附逐条再分发许可；发布前需重新核对 IAEA 当前条款 |

没有使用 APK、`REA_ARTIFACT`、解包 SQLite 或其他远程服务生成同位素资产。所有读取均为只读；脚本不联网下载。

### 字段约定

| 字段 | 约定 |
| --- | --- |
| `elementNumber` | 1–118 的原子序数。 |
| `symbol` | 与元素主表完全一致的化学符号。 |
| `nucleid` | 质量数；异构态追加一个小写后缀，目前仅 `239n`。 |
| `mass` | 原子质量（u）；IAEA 微 u 转 u，IAEA 无值时用 NUBASE mass excess，系统估计质量保持 `null`。 |
| `period` | 半衰期数值幅度；只保留 `<`、`>`、`>=`、`~` 以外的数值部分，不混入单位。 |
| `periodUnit` | Kotlin parser 允许的单位 ID；稳定、未知分别用 `stable`、`unknown`。 |
| `periodUnitLabel` | 面向 UI 的中文单位标签。 |
| `periodQualifier` | 每条记录必有；`null`、`<`、`>`、`>=` 或 `~`。 |
| `stable` | NUBASE 稳定性的布尔投影；稳定行必须同时具有有效质量并清空半衰期数值。 |
| `spin` | IAEA `jp` 优先，缺失时用 NUBASE 自旋与宇称。 |

`isotope_audit.json` 额外保留 `massSource`、`periodSource`、两源调和列表和逐条来源。Android 资产刻意只输出 parser 需要的字段，以减少运行时负担。

### 完整性与冲突

- 最终 3385 条：3384 ground + 1 U-239n。
- 稳定 253 条；质量空值 29 条；未知半衰期 32 条。
- IAEA STABLE 被 NUBASE 改判非稳定：Ge-76。
- NUBASE 稳定而 IAEA 未标稳定：Cr-50, Zn-70, Te-123, Xe-124, Xe-134, Ba-132, Ce-138, Ce-142, W-183, Pb-204。
- K-32、Zn-54、Sr-89、Nb-92、Nb-94、In-127、Os-184 均按非稳定发布。
- In-113、Te-120、I-127 均按稳定发布，半衰期值为 `null`。
- U-239n 必须存在，`mass=null`、`stable=false`。
- 1–118 每个元素至少有一条 ground；任何缺失都会使脚本失败。

### 已知风险

1. NUBASE 对极缺数据核素使用系统估计（`#`）；本管线不会把这些估计值伪装成实验质量。K-32、U-239n 因此保留质量空值。
2. 跨单位比较仍需下游显式换算；`period` 只是所选单位下的数值幅度。
3. `femtosecond` 不在 Kotlin parser 允许集合内，能量单位回退会跳过它并使用 `picosecond` 或 `attosecond`；这是 schema 兼容性边界，不是物理上禁止飞秒。
4. 稳定判定是“NUBASE `stbl`”，不等同于绝对无限寿命；双 beta 衰变等实验室可观测过程仍可能出现在衰变模式字段中。
5. IAEA NuDat 许可文本风险最高：若正式发布，应先确认 IAEA/NuDat 当前条款或取得明确授权；NUBASE 的 CC BY 3.0 要求保留署名、标题、引用与 DOI。

### 复现

```powershell
python -B PeriodicTableMaintain/scripts/build_nuclide_reference.py `
  --nubase C:\Users\Aigooz\.codex\tmp\isotope_authority\nubase_4.mas20 `
  --iaea C:\Users\Aigooz\.codex\tmp\PT-isotope-authority-20261129\iaea-ground-states.csv
python -B PeriodicTableMaintain/scripts/clean_isotopes.py
```

权威中间快照：`scripts/data/nuclide_reference_authority.json`，SHA-256 `476fedd5e4d490a3d1474f2f3f3de6547005aa79108ff2e2d4b158ccae5b77fc`。

## 化学物质与化学式索引

生成日期：2026-12-01。交付文件：`app/src/main/assets/compound_references.json`。覆盖 **72** 种常用有机与无机化学物质：无机 **36** 种、有机 **36** 种。该范围包含 O₂、O₃、N₂ 等单质，因此界面统一使用“化学物质”而不是“化合物”。

### 数据边界

- 每条记录使用稳定 `id` 作为身份键，`formula` 保留可被现有 `MolarMassCalculator` 解析的 ASCII 化学式；界面单独生成 Unicode 下标显示，不把“化学式相同”误当作“分子身份相同”。五水硫酸铜和无水硫酸铜是不同物质，前者不使用 `CuSO4` 作为化学式别名。
- 中文名称、中文简介、常见用途和安全提示是工程维护者独立撰写的教育性短文本；未批量复制 PubChem、百科、SDS 或供应商目录的文字、图片或实验数据。
- 2026-12-01 对 72 条记录的英文名/分子式身份做了 PubChem PUG REST 检索性交叉核对。PubChem 返回的分子式可能按不同元素顺序排列（例如 `H3N` 与 `NH3`），这不表示组成不同；铁(III) 氧化物通过 PubChem CID `518696` 核对为 `Fe2O3`。
- 元数据中的内容许可明确为 `TBD`，来源条目保留 URL、访问日期、用途和许可风险；在该声明与项目级许可证完成前，该文件不得作为已授权数据集再分发。
- 该索引用于学习检索，不是实验配方、危险品处置、医疗建议或精密分析的权威数据源。同一分子式可能对应异构体；盐、水合物、混合物和带电物种需要独立身份。

### 校验

`CompoundReferenceTest` 会检查根记录数量、有机/无机分布、ID 唯一性、非法记录拒绝、化学式可被摩尔质量解析，以及 `H2O`、`H₂O`、`乙醇`、`ethanol`、`C2H5OH` 等检索路径。发布门禁不把该索引当作已获得第三方数据再分发许可的证明。

## 化学参考库与分子偶极矩

交付文件：

- `app/src/main/assets/chemistry_reference.json`
- `app/src/main/assets/molecular_dipoles.json`

`chemistry_reference.json` 是工程维护的离线教学参考快照，提供术语词典、112 条按 14 类组织的教学反应样本、溶解性矩阵、指示剂、定性检验、烷烃、多环芳烃、标准还原半反应序、标准电极电位、常数和元素级中子截面等结构化字段。反应库不是“所有有机与无机反应”的穷举；界面另提供通用化学方程式配平器，用于检查用户自行输入方程的元素与电荷守恒，不推断产物、条件、机理或产率。中子截面来源只报告元素级标量，未限定能量、靶核素与反应道，因此不能解释为热中子吸收或散射截面。

`molecular_dipoles.json` 的分子偶极矩来自 NIST Computational Chemistry Comparison and Benchmark Database：

| 项目 | 内容 |
| --- | --- |
| 来源 | NIST CCCBDB, Standard Reference Database 101 |
| 版本 | Release 22（2022-05） |
| 查询页 | <https://cccbdb.nist.gov/diplistx.asp> |
| 单位说明 | <https://cccbdb.nist.gov/dipunitsx.asp> |
| 数据单位 | Debye（D） |
| SI 换算 | `1 D = 3.335641×10⁻³⁰ C·m` |
| 离线范围 | 40 种常见分子的紧凑教学摘录，不复制完整数据库 |

使用边界：

1. 偶极矩是分子性质，不是元素性质；同分异构体可以有不同偶极矩，因此记录使用稳定 `id` 区分物种。
2. 本应用只展示已核对过的实验值或来源明确标注的计算值；对称分子的零值可同时由分子对称性解释。
3. 数值随振动、电子态、温度和同位素取代而略有差异，不能用于精密计量或工程仿真。
4. NIST 名称与标识属于其权利人；应用不暗示 NIST 对本项目、维护版或改动的认可。正式公开发布前仍需复核 CCCBDB 页面当前的使用和再分发条款。
5. `MolecularDipoleDataTest` 校验 JSON 可解析、ID 唯一、数值有限且非负，并固定核验核心实验值；新增记录必须逐条追溯到 CCCBDB，不能以记忆或估算值填充。
