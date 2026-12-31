# 严格全量优化：允许访问改写与类重打包，配合 R8 full mode 最大化裁剪
-repackageclasses
-allowaccessmodification

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class moe.hoshikuze.reader.** {
    *** Companion;
}
-keepclasseswithmembers class moe.hoshikuze.reader.** {
    kotlinx.serialization.KSerializer serializer(...);
}
# json-path
-dontwarn com.jayway.jsonpath.**
-dontwarn org.slf4j.**

# Rhino（JS 规则引擎）：内部反射构造 native 包装类
# Rhino 在 Android 上跳过 Codegen，ScriptRuntime 也固定使用解释模式。
# 未启用 CommonJS 模块下载、脚本对象序列化。只让 R8 按引用处理这些包，保留反射和脚本桥。
-keep class !org.mozilla.javascript.optimizer.**,!org.mozilla.javascript.commonjs.module.provider.**,!org.mozilla.javascript.serialize.**,org.mozilla.javascript.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**

# biometric 1.4.0 中仅 API 28 旧版指纹对话框使用的 appcompat 已被排除（minSdk 33，运行期不可达）
-dontwarn androidx.appcompat.**

# 来源脚本通过 Rhino 反射调用这些公开字段和方法；ClassShutter 还按原包名放行它们。
-keep class moe.hoshikuze.reader.core.source.js.*Bridge,
            moe.hoshikuze.reader.core.source.js.JsCache,
            moe.hoshikuze.reader.core.source.js.JsRequest,
            moe.hoshikuze.reader.core.source.js.StrResponse,
            moe.hoshikuze.reader.core.source.js.JsElement,
            moe.hoshikuze.reader.core.source.js.JsElements,
            moe.hoshikuze.reader.core.source.js.JsAttribute,
            moe.hoshikuze.reader.core.source.js.JsAttributes,
            moe.hoshikuze.reader.core.source.js.JsIterator,
            moe.hoshikuze.reader.core.source.js.JsConnection,
            moe.hoshikuze.reader.core.source.js.SymmetricCrypto,
            moe.hoshikuze.reader.core.source.js.JdkCompat,
            moe.hoshikuze.reader.core.source.js.*Shim {
    public <fields>;
    public <methods>;
}

# 主题颜色槽位与动态取色经反射访问 Miuix 的 internal 入口，保留其类与方法名
-keep class top.yukonga.miuix.kmp.theme.ColorsKt {
    public *** getLocalColors();
}
-keep class top.yukonga.miuix.kmp.theme.ThemeControllerKt {
    public *** colorsFromSeed*(...);
}
