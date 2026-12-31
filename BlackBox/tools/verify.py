"""Compare the incremental build against the matching original package."""
import re, struct, sys
from zipfile import ZipFile

def classes(data):
    def word(i):
        return struct.unpack_from('<I',data,i)[0]
    strings, types = word(60), word(68)
    count, offset = word(96), word(100)
    result=set()
    for i in range(count):
        idx=word(offset+32*i)
        p=word(strings+4*word(types+4*idx))
        while data[p]&128:
            p+=1
        result.add(data[p+1:data.index(b'\0',p+1)])
    if len(result)!=count:
        raise ValueError('Duplicate classes')
    return result

def entries(z):
    return {n for n in z.namelist() if not re.fullmatch(r'META-INF/[^/]+\.(SF|MF|RSA|DSA|EC)',n)}

with ZipFile(sys.argv[1]) as old, ZipFile(sys.argv[2]) as new:
    if new.testzip() or entries(new)!=entries(old):
        raise ValueError('Invalid ZIP or unexpected entry set')
    changed=[n for n in entries(old) if new.read(n)!=old.read(n)]
    if changed!=['classes2.dex']:
        raise ValueError(changed)
    before,after=[classes(z.read('classes2.dex')) for z in (old,new)]
    if before!=after:
        raise ValueError(before^after)
    for marker in [b'getTransactionItems', b'getActivityToken', b'transactionValue']:
        if marker not in new.read('classes2.dex'):
            raise ValueError(marker)
    print(sys.argv[2],len(after),'secondary classes; unchanged manifest, resources, primary DEX and native libraries')
