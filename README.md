# Salary Pulse

一个基于 JavaFX 的工资实时看板，支持月薪/日薪模式、午休扣除、透明度调节、托盘驻留和紧凑悬浮模式。

## 运行

```powershell
mvn javafx:run
```

## 打包为 Windows exe

1. 安装 JDK 17，并确保 `jpackage` 可用。
2. 执行：

```powershell
.\build-exe.ps1
```

生成结果会输出到 `dist` 目录。

## 图标

如果你要自定义桌面图标，请把 `src/main/resources/app-icon.ico` 放进去，脚本会自动优先使用它。
