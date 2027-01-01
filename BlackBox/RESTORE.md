# BlackBox 2.1.3 目录读写排查版

本版只使用 Gradle Release 构建。安装 ID 分别为 top.rebuild.blackboxa32 和 top.rebuild.blackboxa64，支持双架构的设备可以并装。旧包名的数据不会自动迁移。app/src 的 128 个文件逐字节匹配重建版 2.1.0。没有主页文件管理菜单。原版增量脚本不能生成本版。

## 2.1.3 排查记录

IOCore 和目录创建服务使用相同的 StorageRouter。输入采用已绑定的 ApplicationInfo，存储根在分身存储代理初始化之前记录。主卷优先使用 Android 公开 API。若系统拒绝卷查询，仍有可能没有可用卷。外部存储必须可用且可写。Download 透传需要系统对对应真实目录的直接访问权限，本版不申请额外权限。

媒体访问提供分身进程内的基础集合，覆盖标准虚拟公共目录，不扫描真实透传目录。支持常见的集合或单项查询、按 ID 查询、创建、打开。单次扫描上限 10000 项。复杂筛选、排序、删除、更新、缩略图和完整 MediaStore 语义不支持。设备上若本地提供者未就绪，可能仍无法使用媒体库。

## 真机检测

安装独立 StorageCheck.apk 后在 BlackBox 中添加“分身路径检测”，从分身运行“检测目录与读写”。单独在桌面直接打开时测到的是手机系统默认行为。没有申请额外权限。测试创建随机临时文件并尝试清理，写入失败或进程被中止时可能留下少量测试文件。选择文件检测只使用非敏感小文件，导入的副本不会自动清除。复制报告前请检查并遮盖设备信息或目录名。报告不包含文件内容。

“通过”表示对应操作成功，不证明物理路径已隔离。注意观察 files、SQLite 和主卷的实际路径，比较 /sdcard、/storage/self/primary 与 /storage/emulated/0。若仅 SQLite 失败，应另查外部存储的文件锁和 WAL。若仅媒体查询失败，需排查设备系统的内容提供者。检测器源码位于 tools/storage-check，执行 build.sh 构建未签名包，需设置 ANDROID_HOME 和 JAVA_HOME。

## 数据与升级

先备份再测试。2.1.1 的磁盘及内部系统配置不自动导入，也不删除。从 2.1.1 迁移时需要重新添加分身。2.1.2 双包名版的虚拟磁盘位置保持不变。卸载、清除数据可能同时删除新旧数据。建议使用独立测试设备。

宿主 getExternalFilesDir("blackbox") 下的 VirtualDisk 是虚拟盘根。没有内部回退。外部存储不可用时初始化失败。保留 blackbox 这一级以适配原生库。u 为非负虚拟用户 ID，p 为包名。

| 逻辑路径 | 相对于 VirtualDisk |
|---|---|
| /data/data/p 或 /data/user/0/p | u/data/user/0/p |
| /data/user_de/0/p | u/data/user_de/0/p |
| /sdcard 或 /storage/emulated/0 | u/storage/emulated/0 |
| /sdcard/Android/data/p | u/storage/emulated/0/Android/data/p |
| 虚拟系统服务、进程、缓存 | system、proc、cache |
| 自行安装的包与原生库 | data/app/p |

每个用户独立保存数据，包索引和虚拟系统服务仍由宿主统一管理。直接使用手机上已安装的应用时仍引用系统提供的程序文件。宿主自身数据、Android 运行时生成的文件受系统控制。外部私有存储不等同于设备加密存储，不保证开机解锁前访问、可执行库加载、数据库锁或权限位兼容。

## 文件操作

普通路径经框架映射。每个虚拟用户的 Download/BlackBox64 或 Download/BlackBox32 对应手机 Download/同名目录/u。只有系统已允许直接读写且目录就绪时才启用。受分区存储限制时不会自动获取额外权限，不支持用 SAF 授权模拟任意原生路径。使用该目录时修改和删除会影响手机上的真实文件。删除虚拟用户仅清理该用户虚拟目录。

支持常见系统文档打开、图片选择、多选、目录复制和创建文档请求。读取返回副本 URI。可识别的主卷文档尽量保留公共相对路径，其他文件放到 Download/Imported。目录导入需要确认，最多 1000 项、32 层。冲突加序号。保存请求弹出仅针对虚拟盘的系统样式确认框，提供六个公共目录。没有真实保存操作。副本与原文件不会同步。

支持 DocumentsProvider 的系统文件管理器中可查找 BlackBox · VirtualDisk。设备用户经系统授权可访问虚拟盘，包括应用私有文件及系统配置。请勿向不可信应用授权根目录。不要在运行时修改系统元数据。不同系统对文件管理器入口的支持不同。

## 验证边界

这是同一宿主 UID 下的兼容层，不能当作独立 Android 系统的安全隔离。未改原生 SO，直接原生系统调用、其他存储卷、厂商选择器、特殊 URI 和缓存的 Provider 可能不经过 Java 映射。框架阻止常规分身请求直连真实 media 服务，未实现完整虚拟 MediaStore。依赖媒体数据库的分身可能无法列出文件。未完成 ARM 真机、跨进程 URI、SQLite 和真实隧道验证。

在工程根目录运行 JVM 测试

```bash
javac -d /tmp/box-test Bcore/src/main/java/top/niunaijun/blackbox/core/env/{StoragePaths,DiskLayout,StorageRouter}.java tools/*Test.java
java -cp /tmp/box-test StoragePathsTest
java -cp /tmp/box-test DiskLayoutTest
java -cp /tmp/box-test StorageRouterTest
```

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
