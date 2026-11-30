"""Build the client visuals module against an installed Fabric instance."""
import argparse
import hashlib
import json
from pathlib import Path
import os
import re
import shutil
import subprocess
import tempfile
import zipfile

HERE = Path(__file__).resolve().parent
PACK = HERE.parents[1]
parser = argparse.ArgumentParser()
parser.add_argument('--game-dir', type=Path, required=True)
parser.add_argument('--jdk', type=Path, required=True)
parser.add_argument('--version', required=True)
args = parser.parse_args()
assert re.fullmatch(r'\d+\.\d+\.\d+', args.version)
game = args.game_dir.resolve()
build_root = HERE / '.build'
build_root.mkdir(exist_ok=True)
mc = next((game / '.fabric/remappedJars').rglob('client-intermediary.jar'))
jars = [mc] + sorted((game / 'libraries').rglob('*.jar')) + sorted((game / '.fabric/processedMods').glob('*.jar')) + sorted((game / 'mods').glob('*.jar'))
classpath = os.pathsep.join(map(str, jars))
output = HERE / ('vanilla-epic-visuals-'+args.version+'.jar')
with tempfile.TemporaryDirectory(dir=build_root) as directory:
    classes = Path(directory)
    sources = sorted(str(path) for path in HERE.glob('*.java'))
    arguments = ['-proc:none', '-encoding', 'UTF-8', '-g:none', '-classpath', classpath, '-d', str(classes)] + sources
    argument_file = classes / 'javac-args.txt'
    argument_file.write_text('\n'.join('"' + value.replace('\\', '\\\\').replace('"', '\\"') + '"' for value in arguments), encoding='utf-8')
    subprocess.run([str(args.jdk / 'bin/javac.exe'), '@' + str(argument_file)], check=True)
    metadata = {
        'schemaVersion': 1, 'id': 'vanilla_epic_visuals', 'version': args.version,
        'name': 'Vanilla Epic - Letras y Vuelo', 'environment': 'client',
        'description': 'Letras 3D ancladas al terreno y animaciones de vuelo.',
        'entrypoints': {'client': ['local.vanillaepic.visuals.LyricsWorld']},
        'mixins': ['vanilla-epic-visuals.mixins.json'],
        'depends': {'fabricloader': '>=0.16.9', 'fabric-api': '*', 'minecraft': '1.21.1', 'java': '>=21', 'lyricsplus': '>=3.0.0'},
    }
    mixins = {
        'required': True, 'package': 'local.vanillaepic.visuals.mixin',
        'compatibilityLevel': 'JAVA_21', 'client': ['PlayerFlightMixin', 'ElytraWingsMixin'],
        'injectors': {'defaultRequire': 1},
    }
    staged_jar = classes / output.name
    with zipfile.ZipFile(staged_jar, 'w', zipfile.ZIP_DEFLATED) as archive:
        files = {
            'fabric.mod.json': json.dumps(metadata, ensure_ascii=False).encode('utf-8'),
            'vanilla-epic-visuals.mixins.json': json.dumps(mixins).encode('utf-8'),
        }
        files.update({path.relative_to(classes).as_posix(): path.read_bytes() for path in classes.rglob('*.class')})
        for name, content in sorted(files.items()):
            entry = zipfile.ZipInfo(name, (2020, 1, 1, 0, 0, 0))
            archive.writestr(entry, content, zipfile.ZIP_DEFLATED)
    # Published versions stay immutable so older pinned manifests keep working.
    relative = output.relative_to(PACK).as_posix()
    published = subprocess.run(['git', '-c', f'safe.directory={PACK.as_posix()}', 'show', 'HEAD:' + relative],
                               cwd=PACK, capture_output=True)
    if published.returncode == 0 and published.stdout != staged_jar.read_bytes():
        raise SystemExit('Use a new --version to change a published artifact.')
    shutil.copy2(staged_jar, output)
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
