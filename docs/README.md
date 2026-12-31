# MTR-Station-Decoration-Addon

普通与刚性接触网、站牌、山手线标牌和车站装饰。旧版过渡线可在加载时转换。

## 1.21.1 维护版

站牌按实际容量接收 1 行或 3 行，每行最多 2048 字符。四个探针只在开发环境显式设置 -Dmsd.enableProbes=true 时注册。

入口在 neoforge/src/main/java/top/mcmtr。接触网还复用 Fabric 下的 core。改迁移逻辑时保留源目录和已有新格式线路，核对双向端点与偏移。

## 构建

JDK 21，NeoForge 1.21.1，编译基线为官方 MTR 4.1.0-beta.2。buildSrc 还需要 JDK 8 工具链。后续 Beta 可加载，升级时需复核接口。

```sh
bash gradlew -Pminecraft_version=1.21.1 :neoforge:assemble
```

## 1.4.5 Compat 1（2027-01-01）

- 修复站牌编辑权限和文字行数校验，限制模型旋转角度。
- 修复山手线标牌残缺时跨段查找和重复放置问题。
- 旧过渡线完成双向配对与回读核对后再归档，正式环境不注册探针命令。

[上游 4.0.0](https://github.com/AIDA64S/MTR-Station-Decoration-Addon/tree/14b0a8c9) 对应 upstream。本次已编译打包，游戏内回归待做。
