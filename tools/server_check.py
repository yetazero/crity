from __future__ import annotations

import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PORT = 55871
BOOTED = 'Hytale Server Booted!'
ENABLED = 'Enabled plugin yetazero:Crity'
TROUBLE = ('Crity', 'Exception')
CHECK_TOOL = 'com.yetazero.crity.servercheck'
WEAPONS_READ = 'Crity: read'
SWITCHED_OFF = 'is off for everyone'
SHOTS_DONE = re.compile(r'SHOTS_(OK|FAIL)[^\x1b\n]*')
SHOT = re.compile(r'Crity shot [^\x1b\n]*')
AIM_DONE = re.compile(r'AIM_(OK|FAIL)[^\x1b\n]*')
AIM = re.compile(r'Crity aim (?!yetazero)[^\x1b\n]*')
GUARD_DONE = re.compile(r'GUARD_(OK|FAIL)[^\x1b\n]*')
LEAKS_DONE = re.compile(r'LEAKS_(OK|FAIL)[^\x1b\n]*')
WHEEL_DONE = re.compile(r'WHEEL_(OK|FAIL)[^\x1b\n]*')
STATUS = re.compile(r'Crity status: ([^\x1b\n]*)')
HEALTHY = '0 modules failing, 0 assets missing, game numbers replaced'
WEAPON = re.compile(r'Crity weapon (\S+)(?: carried)?: ([^\x1b]*)')
SHORTBOW = 'Weapon_Shortbow_Iron'
DAMAGE = re.compile(r'Crity damage (\S+): ([^\x1b]*)')
DAGGER_HITS = ('Weapon_Daggers_Mithril', 'Primary 12.0, 15.0, 25.0; Primary charged 61.0, 92.0; Ability1 49.0, 61.0, 73.0, 74.0, 92.0, 110.0')
THROWN = ['Weapon_Bomb_Fire', 'Weapon_Bomb_Potion_Poison', 'Throwable_Explosive_Barrel']
SHORTBOW_CHARGES = ['0.10', '0.30', '0.60', '0.90', '1.20']
CHARGE = re.compile(r'projectile (\S+)s')
VOLLEY = re.compile(r'projectile \S+s x3 ')
EXPECTED_REACH = {'Weapon_Sword_Iron': 2.25, 'Weapon_Mace_Iron': 3.0, 'Weapon_Daggers_Iron': 2.0, 'Weapon_Spear_Iron': 3.0}


def wait(log: Path, marker: str, seconds: float, process: subprocess.Popen) -> str:
    end = time.monotonic() + seconds
    while time.monotonic() < end and process.poll() is None:
        text = log.read_text(errors='replace')
        if marker in text:
            return text
        time.sleep(0.5)
    raise SystemExit(f'SERVER_CHECK_FAIL no "{marker}" (see {log})')


def main(argv: list[str]) -> int:
    if len(argv) != 1:
        print('usage: python3 tools/server_check.py /path/to/Hytale/install/pre-release/package')
        return 2
    package = Path(argv[0])
    game = package / 'game/latest'
    java = package / 'jre/latest/bin' / ('java.exe' if os.name == 'nt' else 'java')
    jar = next((ROOT / 'build/libs').glob('Crity-*.jar'))
    trials = ROOT / 'build/serverCheck/CrityServerCheck.jar'
    work = Path(tempfile.mkdtemp(prefix='crity-check-'))
    (work / 'mods').mkdir()
    shutil.copy2(jar, work / 'mods/Crity.jar')
    shutil.copy2(trials, work / 'mods/CrityServerCheck.jar')
    log = work / 'server.log'
    with log.open('w') as out:
        process = subprocess.Popen([str(java), '-Xmx2G', '-jar', str(game / 'Server/HytaleServer.jar'), '--assets', str(game / 'Assets.zip'),
                                    '--auth-mode', 'offline', '--disable-sentry', '--bind', f'localhost:{PORT}'],
                                   cwd=work, stdin=subprocess.PIPE, stdout=out, stderr=subprocess.STDOUT, text=True)
        try:
            wait(log, BOOTED, 240, process)
            wait(log, ENABLED, 5, process)
            process.stdin.write('crity weapons\n')
            process.stdin.flush()
            wait(log, WEAPONS_READ, 60, process)
            process.stdin.write('crity feature aim off\n')
            process.stdin.flush()
            wait(log, SWITCHED_OFF, 30, process)
            process.stdin.write('crityshots\n')
            process.stdin.flush()
            wait(log, 'SHOTS_', 120, process)
            process.stdin.write('crityaim\n')
            process.stdin.flush()
            wait(log, 'AIM_', 120, process)
            process.stdin.write('crityguard\n')
            process.stdin.flush()
            wait(log, 'GUARD_', 60, process)
            process.stdin.write('crityleaks\n')
            process.stdin.flush()
            wait(log, 'LEAKS_', 60, process)
            process.stdin.write('critywheel\n')
            process.stdin.flush()
            wait(log, 'WHEEL_', 60, process)
            process.stdin.write('crity status\n')
            process.stdin.flush()
            wait(log, 'Crity status:', 60, process)
            process.stdin.write('stop\n')
            process.stdin.flush()
            process.wait(timeout=60)
        finally:
            if process.poll() is None:
                process.terminate()
                process.wait(timeout=20)
    text = log.read_text(errors='replace')
    trouble = [line for line in text.splitlines() if all(word in line for word in TROUBLE)
               or (('SEVERE' in line or 'WARN' in line) and 'crity' in line.lower() and 'Skipping pack' not in line and CHECK_TOOL not in line)]
    if trouble:
        print('\n'.join(trouble[:20]))
        print(f'SERVER_CHECK_FAIL (see {log})')
        return 1
    weapons = {m.group(1): m.group(2) for m in map(WEAPON.search, text.splitlines()) if m}
    wrong = [f'{name}: {weapons.get(name, "not read")}' for name, reach in EXPECTED_REACH.items()
             if f'reach {reach:.2f}' not in weapons.get(name, '')]
    bows = [name for name, line in weapons.items() if 'Shortbow' in name and 'projectile' in line]
    bombs = [name for name, line in weapons.items() if 'Bomb' in name and 'blast' in line]
    wrong += [f'{name}: {weapons.get(name, "not read")}' for name in THROWN if 'projectile' not in weapons.get(name, '')]
    plain, _, special = weapons.get(SHORTBOW, '').partition(' | special: ')
    if sorted(CHARGE.findall(plain)) != SHORTBOW_CHARGES or not VOLLEY.search(special):
        wrong.append(f'{SHORTBOW}: {weapons.get(SHORTBOW, "not read")}')
    hits = {m.group(1): m.group(2).strip() for m in map(DAMAGE.search, text.splitlines()) if m}
    if hits.get(DAGGER_HITS[0]) != DAGGER_HITS[1]:
        wrong.append(f'{DAGGER_HITS[0]} hits: {hits.get(DAGGER_HITS[0], "not read")}')
    if wrong or not bows or not bombs:
        print('\n'.join(wrong) or ('no shortbow read as a projectile weapon' if not bows else 'no bomb read with an explosion'))
        print(f'SERVER_CHECK_FAIL weapons read wrong (see {log})')
        return 1
    print(f'WEAPONS_OK {len(weapons)} weapons read')
    print('\n'.join(m.group(0) for m in map(SHOT.search, text.splitlines()) if m))
    shots = next((m.group(0) for m in map(SHOTS_DONE.search, text.splitlines()) if m), 'SHOTS_FAIL no result')
    if not shots.startswith('SHOTS_OK'):
        print(f'SERVER_CHECK_FAIL {shots} (see {log})')
        return 1
    print(shots)
    print('\n'.join(m.group(0) for m in map(AIM.search, text.splitlines()) if m))
    aim = next((m.group(0) for m in map(AIM_DONE.search, text.splitlines()) if m), 'AIM_FAIL no result')
    if not aim.startswith('AIM_OK'):
        print(f'SERVER_CHECK_FAIL {aim} (see {log})')
        return 1
    print(aim)
    guard = next((m.group(0) for m in map(GUARD_DONE.search, text.splitlines()) if m), 'GUARD_FAIL no result')
    if not guard.startswith('GUARD_OK'):
        print(f'SERVER_CHECK_FAIL {guard} (see {log})')
        return 1
    print(guard)
    leaks = next((m.group(0) for m in map(LEAKS_DONE.search, text.splitlines()) if m), 'LEAKS_FAIL no result')
    if not leaks.startswith('LEAKS_OK'):
        print(f'SERVER_CHECK_FAIL {leaks} (see {log})')
        return 1
    print(leaks)
    wheel = next((m.group(0) for m in map(WHEEL_DONE.search, text.splitlines()) if m), 'WHEEL_FAIL no result')
    if not wheel.startswith('WHEEL_OK'):
        print(f'SERVER_CHECK_FAIL {wheel} (see {log})')
        return 1
    print(wheel)
    status = next((m.group(1) for m in map(STATUS.search, text.splitlines()) if m), 'no report')
    if not status.startswith(HEALTHY):
        print(f'SERVER_CHECK_FAIL status: {status} (see {log})')
        return 1
    print(f'STATUS_OK {status}')
    config = next(work.rglob('Crity.json'), None)
    if config is None:
        print(f'SERVER_CHECK_FAIL Crity.json was not written (see {log})')
        return 1
    if '"DisabledFeatures": "aim"' not in config.read_text():
        print(f'SERVER_CHECK_FAIL switching the aim panel off was not saved in {config}')
        return 1
    print(f'SERVER_CHECK_OK {jar.name} loaded, {config.relative_to(work)} written')
    shutil.rmtree(work, ignore_errors=True)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
