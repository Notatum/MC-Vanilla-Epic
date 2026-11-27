"""Build the original lyric renderer against an installed Fabric instance."""
import argparse
import hashlib
import json
from pathlib import Path
import os
import re
import shutil
import subprocess
import zipfile

HERE = Path(__file__).resolve().parent
PACK = HERE.parents[1]
parser = argparse.ArgumentParser()
parser.add_argument('--game-dir', type=Path, required=True)
parser.add_argument('--jdk', type=Path, required=True)
parser.add_argument('--version', default='1.0.0')
args = parser.parse_args()
assert re.fullmatch(r'\d+\.\d+\.\d+', args.version)
game = args.game_dir.resolve()
classes = HERE / '.build'
classes.mkdir(exist_ok=True)
mc = next((game / '.fabric/remappedJars').rglob('client-intermediary.jar'))
jars = [mc] + sorted((game / 'libraries').rglob('*.jar')) + sorted((game / '.fabric/processedMods').glob('*.jar')) + sorted((game / 'mods').glob('*.jar'))
classpath = os.pathsep.join(map(str, jars))
arguments = ['-proc:none','-encoding','UTF-8','-g:none','-classpath',classpath,'-d',str(classes),str(HERE / 'LyricsWorld.java')]
argument_file = classes / 'javac-args.txt'
argument_file.write_text('\n'.join('"'+s.replace('\\','\\\\').replace('"','\\"')+'"' for s in arguments), encoding='utf-8')
subprocess.run([str(args.jdk / 'bin/javac.exe'),'@'+str(argument_file)], check=True)
output = HERE / ('vanilla-epic-visuals-'+args.version+'.jar')
with zipfile.ZipFile(output,'w',zipfile.ZIP_DEFLATED) as archive:
    metadata = {'schemaVersion':1,'id':'vanilla_epic_visuals','version':args.version,'name':'Vanilla Epic - Letras 3D','description':'Renderer propio de letras en el mundo para LyricsPlus.','environment':'client','entrypoints':{'client':['local.vanillaepic.visuals.LyricsWorld']},'depends':{'fabricloader':'>=0.16.9','fabric-api':'*','minecraft':'1.21.1','java':'>=21','lyricsplus':'>=3.0.0'}}
    archive.writestr('fabric.mod.json',json.dumps(metadata,ensure_ascii=False))
    for path in classes.rglob('*.class'):
        archive.write(path,path.relative_to(classes).as_posix())
sha = hashlib.sha256(output.read_bytes()).hexdigest()
pack = json.loads((PACK / 'pack.json').read_text(encoding='utf-8'))
record = {'project':'vanilla-epic-visuals','version':args.version,'versionId':'own-'+args.version,'path':'mods/'+output.name,'url':'https://raw.githubusercontent.com/Notatum/MC-Vanilla-Epic/main/updater/visuals/'+output.name,'sha256':sha,'size':output.stat().st_size,'side':'client','sourcePath':output.relative_to(PACK).as_posix()}
pack['files'] = [f for f in pack['files'] if f['project'] != record['project']] + [record]
(PACK / 'pack.json').write_text(json.dumps(pack,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
# Seed only local verification caches before the first public release exists.
for cache in [PACK.parent / '.server-cache/objects',game.parent / 'cache/updater/objects']:
    if cache.parent.exists():
        cache.mkdir(parents=True,exist_ok=True)
        shutil.copy2(output,cache / sha)
print('BUILT_OWN_VISUALS',output.name,output.stat().st_size,sha)
