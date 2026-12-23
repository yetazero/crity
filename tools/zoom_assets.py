from __future__ import annotations

import json
from pathlib import Path

SERVER = Path(__file__).resolve().parents[1] / 'src/main/resources/Server/Item'
STRENGTHS = (1.5, 2, 2.5, 3, 4, 5, 6, 8, 10)
LONGEST_SECONDS = 600
LERP = 0.15


def name(strength: float) -> str:
    return f'Crity_Zoom_{str(strength).replace(".", "_")}'


def main() -> None:
    held = SERVER / 'Interactions/Crity'
    roots = SERVER / 'RootInteractions/Crity'
    held.mkdir(parents=True, exist_ok=True)
    roots.mkdir(parents=True, exist_ok=True)
    for strength in STRENGTHS:
        zoom = {
            'MagnificationMultiplier': strength,
            'MouseSensitivityMultiplier': round(min(1.0, 1.5 / strength), 3),
            'ForcePerspective': 'FirstPerson',
            'LodMultiplier': round(min(3.0, max(1.0, strength / 2)), 2),
            'InLerp': LERP,
            'OutLerp': LERP,
        }
        (held / f'{name(strength)}_Hold.json').write_text(json.dumps(
            {'Type': 'Simple', 'RunTime': LONGEST_SECONDS, 'Effects': {'Zoom': zoom}}, indent=2) + '\n')
        (roots / f'{name(strength)}.json').write_text(json.dumps({'Interactions': [f'{name(strength)}_Hold']}, indent=2) + '\n')
    print(f'{len(STRENGTHS)} zoom strengths')


if __name__ == '__main__':
    main()
