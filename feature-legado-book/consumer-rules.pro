# S2 Step 1B：legado 依赖（jsoup / glide / androidx 注解）在 compileOnly 期引用了
# javax.annotation.Nullable / ParametersAreNonnullByDefault（JSR-305，运行期不需要），
# R8 缺类会在 release 打包时报错；这里按 AGP 生成的 missing_rules 建议直接 dontwarn。
-dontwarn javax.annotation.**
