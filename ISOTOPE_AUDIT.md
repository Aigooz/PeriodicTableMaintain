# 同位素数据清洗审计

## 结果

- 地面态：**3384**
- 异构态：**1**（仅 U-239n）
- 最终记录：**3385**
- NUBASE 稳定核素：**253**
- 质量空值：**29**
- 半衰期未知：**32**
- 权威中间快照 SHA-256：`476fedd5e4d490a3d1474f2f3f3de6547005aa79108ff2e2d4b158ccae5b77fc`

## 权威优先级

1. NUBASE2020 决定稳定集合和稳定状态。只要 NUBASE 为 `stbl`，最终半衰期必为 `null`、单位为 `stable`，即使 IAEA NuDat 有数值也不保留。
2. IAEA NuDat 优先提供质量、半衰期数值和单位。质量先转成 u；能量单位的半衰期只用 `half_life_sec` 转换。
3. IAEA 标为 STABLE、但 NUBASE 非稳定时，最终按 NUBASE 判为非稳定，并尽量保留 NUBASE 数值半衰期。
4. IAEA 缺质量时使用 NUBASE mass excess；带 `#` 的系统估计不填成实验质量。未知质量和半衰期保持 `null` / `unknown`。

## 身份选择

- IAEA 原始 3386 行，排除 3 条 Z=0 中子记录后为 3383 条地面态。
- 显式补入 NUBASE-only 的 K-32：其 NUBASE 质量为系统估计 `21990#`，因此最终质量为空；NUBASE 无半衰期且非稳定，最终为 `unknown`。
- NUBASE 另外唯一一条已知质量、但 IAEA 未收录的 Li-13 不进入 3384 行工程集合；其身份不用于发布计数。
- 同位素同质异位态仅显式加入 U-239n。NUBASE 的 mass excess `53070#` 属系统估计，故质量为空；半衰期 `>250 ns` 保留为 250 + `>`。

## 两源调和

- IAEA STABLE 被 NUBASE 改判非稳定：Ge-76。
- NUBASE 稳定、IAEA 未标稳定：Cr-50, Zn-70, Te-123, Xe-124, Xe-134, Ba-132, Ce-138, Ce-142, W-183, Pb-204。
- IAEA 质量不兼容、由 NUBASE 替换：无。
- Sr-89 半衰期采用 IAEA `50.563 d`；NUBASE-only K-32 无半衰期。
- In-127 的 IAEA `1.09 s` 与 NUBASE `1.086 s` 均可用，按 IAEA 优先，最终显示 IAEA 值。
- Nb-92、Nb-94、Os-184 采用 IAEA 的数值/单位与限定符；NUBASE 仅提供稳定裁决。

## 结构校验

- NUBASE ground：3557；其中非系统质量 2549，系统估计质量 1008。
- IAEA 初始 STABLE：244；NUBASE 最终稳定：253。
- 每条最终记录都有 `periodQualifier` 字段，值为 `null` 或明确的 `<`、`>`、`>=`、`~`。
- 非稳定且单位已知的记录均有正数半衰期；`unknown` 单位不得伴随数值或限定符。
- 质量必须能被 Kotlin parser 接受：`0 < mass < 400` 且与质量数相差不超过 0.35 u。

### 稳定半衰期清空

共 253 条 NUBASE 稳定核素；其中 253 条最终为稳定单位且 `period=null`。

## 复现与许可

构建脚本只读取本地文件，不联网下载。三份输入 SHA-256 固定在两个脚本中；任何来源更新都会使生成失败，直到人工复核并修改期望值。

- NUBASE2020 论文及表：Creative Commons Attribution 3.0（CC BY 3.0）；再分发应保留作者、标题、期刊引用和 DOI。
- NUBASE 稳定 CSV 是从 NUBASE 原始表生成的确定性摘录，许可义务随上游。
- IAEA NuDat 快照在本地资料中没有发现逐条再分发许可文本；已在 DATA_SOURCES 标为发布前需复核的上游风险。

完整逐条来源字段见 `app/src/main/assets/isotope_audit.json`。
