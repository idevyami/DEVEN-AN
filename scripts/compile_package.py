import sys, os, glob, subprocess, zipfile, shutil

def build(files_to_compile, dex_target_name="classes7.dex"):
    with open('scripts/build_classpath.txt') as f:
        classpath = f.read().strip()
    
    out_classes = '/tmp/build_out_classes'
    shutil.rmtree(out_classes, ignore_errors=True)
    os.makedirs(out_classes, exist_ok=True)
    
    cmd = ['javac', '-proc:none', '-sourcepath', 'app/src/main/java', '-cp', classpath, '-d', out_classes] + files_to_compile
    res = subprocess.run(cmd, capture_output=True, text=True)
    if res.returncode != 0:
        print("JAVAC COMPILATION ERROR:")
        print(res.stderr[:2000])
        return False
    print("javac SUCCESS! Compiled", len(files_to_compile), "files.")
    
    out_dex = '/tmp/build_out_dex'
    shutil.rmtree(out_dex, ignore_errors=True)
    os.makedirs(out_dex, exist_ok=True)
    
    class_files = []
    for root, dirs, files in os.walk(out_classes):
        for f in files:
            if f.endswith('.class'):
                class_files.append(os.path.join(root, f))
                
    d8_cmd = ['/opt/android/sdk/build-tools/36.0.0/d8', '--min-api', '26', '--output', out_dex] + class_files
    res_d8 = subprocess.run(d8_cmd, capture_output=True, text=True)
    if res_d8.returncode != 0:
        print("D8 ERROR:")
        print(res_d8.stderr)
        return False
    print("d8 SUCCESS! Generated dex files:", os.listdir(out_dex))
    
    apk_path = '.build-outputs/app-debug.apk'
    unaligned = '/tmp/build_unaligned.apk'
    aligned = '/tmp/build_aligned.apk'
    
    with zipfile.ZipFile(apk_path, 'r') as zin:
        with zipfile.ZipFile(unaligned, 'w') as zout:
            for item in zin.infolist():
                if item.filename != dex_target_name:
                    zout.writestr(item, zin.read(item.filename))
            zout.write(os.path.join(out_dex, 'classes.dex'), dex_target_name)
            
    subprocess.run(['/opt/android/sdk/build-tools/36.0.0/zipalign', '-f', '-p', '4', unaligned, aligned], check=True)
    
    subprocess.run([
        '/opt/android/sdk/build-tools/36.0.0/apksigner', 'sign',
        '--ks', 'debug.keystore',
        '--ks-pass', 'pass:android',
        '--key-pass', 'pass:android',
        '--out', apk_path,
        aligned
    ], check=True)
    
    verify_res = subprocess.run([
        '/opt/android/sdk/build-tools/36.0.0/apksigner', 'verify', '-v', apk_path
    ], capture_output=True, text=True)
    if verify_res.returncode == 0:
        print("BUILD & SIGN SUCCESS! Verified APK.")
        return True
    else:
        print("VERIFY ERROR:", verify_res.stderr)
        return False

if __name__ == "__main__":
    files = glob.glob('app/src/main/java/com/example/os/*.java')
    success = build(files, "classes7.dex")
    sys.exit(0 if success else 1)
