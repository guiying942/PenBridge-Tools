# App 2.2 增量补丁（global_haptic）

`app/` 存放 2.0 的 Java 源码。2.2 没有重新编译整包，而是在 **2.0 已编译 APK 的 smali** 上做定点注入再重签名，因此补丁脚本单独放在这里。

## 做了什么

- 在 `com/x1y9/app/MainActivity` 的「触感」分区插入一项「全局手写笔震动纹理」，点击弹出 7 项单选对话框：
  跟随应用 / 钢笔 / 圆珠笔 / 画笔 / 荧光笔 / 铅笔 / 橡皮擦。
- 选中后写入 `pen.xml` 的 `global_haptic_texture`（值：`follow` / `fountain` / `ball` / `brush` / `highlight` / `pencil` / `eraser`），模块读取后下一笔生效。
- 新增 `MainActivity$4`（OnClickListener）承载选项回调；字符串以 `\uXXXX` 转义写入，避免 smali 编码问题。

## 用法

```bash
# 目录要求：./apk 为 2.0 APK 的反编译结果（apktool d）
python patch_app.py
# 之后用 apktool b 重打包，再用新 keystore 签名（2.2 与 2.0 签名不同，覆盖安装会失败）
```

脚本只负责 smali 注入，重打包与签名按上面两步手工执行；`backup/` 目录在原始工作区中保留了 2.0 APK、原 `pen.xml` 与旧 keystore。

> 因为换了签名，升级到 2.2 必须先卸载旧版 `com.x1y9.probe`；LSPosed 的 StylusHook 入口在重启后由 Zygisk 重新注入。
