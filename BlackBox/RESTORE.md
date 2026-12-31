# BlackBox 2.1.0 双架构恢复工程

基础代码来自 [FBlackBox/BlackBox 2.1.0](https://github.com/FBlackBox/BlackBox/tree/823ffcbe8b94055ba68767c7422b4d174550fa86)。保留上游 LICENSE、源文件署名及说明。上游 README 描述的是原项目。提供的 APK、原生库和依赖的许可需分别核查。

## 恢复范围

- 原包两个变体的主 DEX 相同。Bcore/src/main/java 中 204 个 Java 文件均在原 APK 找到对应类。名称对应无法证明每个方法实现完全一致。
- 更改 Bcore 中 HCallbackProxy 和 IPackageManagerProxy，兼容新版启动事务、空回调及 Number 类型的 flags。内部分身接口仍使用 32 位 flags，超出范围的高位不会保留。
- 将 app 的 AppInfo 从 Kotlin 改为 Java，保留访问器和数据类方法。其余 53 个 Kotlin 文件继续采用上游实现。源码中保留了 AIDL 和镜像接口模块。
- 统一编译平台 30 和 Build Tools 30.0.3，使用 Gradle 6.5。停用 Bcore 和 pine-core 的 CMake 任务，改从 Bcore/src/main/jniLibs 打包四个原包 SO。上游 C++ 代码仅供对照，未证明与 SO 一致。
- 不含私钥。请先在测试设备安装，卸载会清除数据。

## 已验证的增量构建

Linux、Python 3、Bash、Java 21，使用下列工具。环境变量指向解压后的实际文件。输入为两个用户提供的 2.1.0 原始 APK，不能传入同名的其他版本。项目根目录执行

```bash
export ANDROID_JAR="$ANDROID_HOME/platforms/android-30/android.jar"
export BUILD_TOOLS="$ANDROID_HOME/build-tools/30.0.3"
export DEX2JAR="$HOME/tools/dex-tools-v2.4/d2j-dex2jar.sh"
export APKTOOL="$HOME/tools/apktool_2.11.1.jar"
export ECJ="$HOME/tools/ecj-3.38.0.jar"
python3 tools/rebuild.py /path/BlackBox32.apk /path/BlackBox64.apk
for n in 32 64; do
  python3 tools/verify.py "/path/BlackBox$n.apk" "out/BlackBox$n-unsigned.apk"
done
```

工具来源为 [dex2jar](https://github.com/pxb1988/dex2jar/releases/tag/v2.4)、[Apktool](https://github.com/iBotPeaches/Apktool/releases/tag/v2.11.1)、[ECJ](https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.38.0/ecj-3.38.0.jar) 和 Android SDK。

脚本从原始 64 位 APK 生成临时编译类路径，对 Bcore 主 Java 目录做编译检查。仅将上述三个 Java 文件产生的 23 个类通过 D8、Apktool 合入每个原包。其余类、资源和清单沿用输入包。修改其他源码不会自动进入增量包。输出已经对齐，需自行用 apksigner 签名。校验脚本对比文件、DEX 类集合及补丁标记，不能代替设备运行测试。

原始输入的 SHA-256

```
7a5591af7bbd9dc9b442fc7fee1e6b221a5d834d16aaba57674a53d7da158192  BlackBox32.apk
9c33aaeabb41417971a3c4364ae1e24f4a67b89df63498bb30e3c34e8f0f5cd6  BlackBox64.apk
```

## 独立源码构建

使用 JDK 11、Android SDK 30 和 Build Tools 30.0.3。Android Studio 可打开根目录。标准任务为

```bash
./gradlew :app:assembleBlackBox32Debug :app:assembleBlackBox64Debug
```

发布版构建命令

```bash
./gradlew :app:assembleBlackBox32Release :app:assembleBlackBox64Release
```

APK 位于 app/build/outputs/apk。标准 Gradle 构建无需输入原 APK，也无需使用增量构建工具。发布包默认未签名。使用自己的签名时无法覆盖其他签名的安装包。

## 与上游的构建差异

- SDK 30 的空值声明要求变更 BaseActivityLifecycleCallback 和 MainActivity 的回调参数，FakeManagerActivity 收到缺少包名的结果时跳过处理。
- Gradle 使用 Maven Central、Google 和 JitPack。对旧组件 StateView、CatLoadingLibrary、FloatingView 和 free_reflection 限定使用阿里云 JCenter 镜像作为补充来源。首次构建需要网络。
- 上游工程包含其他测试变体。这里的验收范围只包括 BlackBox32 和 BlackBox64。不能据此推断其他构建变体、系统版本或设备的兼容性。
- 本工程不包含原开发者的签名材料。实验包应在独立测试设备上验证。检查创建分身、首次启动、重启后再次打开、权限弹窗以及旧数据是否可以加载。
