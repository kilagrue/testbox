"""Incremental 2.1.0 build. Run from project root with both original APKs."""
import os, sys, tempfile, subprocess, zipfile, shutil, re
from pathlib import Path
from zipfile import ZipFile

def run(*args):
    subprocess.run(list(map(str,args)),check=True)

def archive(path, name, data):
    with ZipFile(path,'w') as z:
        z.writestr(name, data)

work=tempfile.TemporaryDirectory()
w=Path(work.name)
bt=Path(os.environ['BUILD_TOOLS'])
sdk=Path(os.environ['ANDROID_JAR'])
apktool=['java','-jar',os.environ['APKTOOL']]
core=Path('Bcore/src/main/java')
sources=[*core.rglob('HCallbackProxy.java'),*core.rglob('IPackageManagerProxy.java'),
         *Path('app/src/main/java').rglob('AppInfo.java')]
if len(sources)!=3 or len(sys.argv)!=3:
    sys.exit('Expected 3 Java sources and two inputs: BlackBox32.apk BlackBox64.apk')
ref=w/'ref.jar'
run('bash',os.environ['DEX2JAR'],'-o',ref,sys.argv[2])
ecj=['java','-jar',os.environ['ECJ'],'-8','-proc:none','-warn:none','-cp',str(sdk)+os.pathsep+str(ref)]
run(*ecj,'-d',w/'check',*core.rglob('*.java'))
run(*ecj,'-d',w/'changed',*sources)
run(bt/'d8','--min-api','21','--lib',sdk,'--classpath',ref,'--output',w,*list((w/'changed').rglob('*.class')))

def decode(data, tag):
    src=w/(tag+'.apk')
    archive(src,'classes.dex',data)
    run(*apktool,'d','-r','-p',w/'fw',src,'-o',w/tag)
    return w/tag/'smali'

changed=decode((w/'classes.dex').read_bytes(),'changes')
def selected(root):
    return {p.relative_to(root) for p in root.rglob('*.smali')
            if p.stem.split('$')[0] in ('HCallbackProxy','IPackageManagerProxy','AppInfo')
            and str(p.relative_to(root)).startswith('top/niunaijun/')}
out=Path('out')
out.mkdir(exist_ok=True)
for bits,abi,original in zip(('32','64'),('armeabi-v7a','arm64-v8a'),sys.argv[1:]):
    with ZipFile(original) as old:
        root=decode(old.read('classes2.dex'),bits)
        files=selected(root)
        if files!=selected(changed) or len(files)!=23:
            raise ValueError('Unexpected class set')
        for f in files:
            shutil.copyfile(changed/f,root/f)
        run(*apktool,'b','-p',w/'fw',root.parent,'-o',w/(bits+'-dex.apk'))
        with ZipFile(w/(bits+'-dex.apk')) as dex:
            data=dex.read('classes.dex')
        raw=w/(bits+'-raw.apk')
        final=out/('BlackBox'+bits+'-unsigned.apk')
        with ZipFile(raw,'w') as z:
            for entry in old.infolist():
                name=entry.filename
                if re.fullmatch(r'META-INF/[^/]+\.(SF|RSA|DSA|EC|MF)',name):
                    continue
                content=old.read(entry)
                if name.startswith('lib/'):
                    if not name.startswith('lib/'+abi+'/'):
                        raise ValueError(name)
                    content=(Path('Bcore/src/main/jniLibs')/name[4:]).read_bytes()
                z.writestr(entry,data if name=='classes2.dex' else content)
        run(bt/'zipalign','-f','4',raw,final)
        run(bt/'zipalign','-c','4',final)
        with ZipFile(final) as z:
            if z.testzip() or z.read('classes2.dex')!=data:
                raise ValueError('APK verification failed')
        print(final)
