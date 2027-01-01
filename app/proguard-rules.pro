# ServiceLoader 通过 META-INF/services 反射发现各 feature 初始化器，R8 需保留实现类
-keep class * implements com.quewan.core.common.FeatureInitializer { *; }
