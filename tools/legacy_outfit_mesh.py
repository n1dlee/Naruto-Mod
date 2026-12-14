"""Extract the chosen 1.12.2 armor constructor branch without running donor code."""

import argparse
import json
import re
import subprocess
from pathlib import Path

from convert_model import parse_lines

INSTRUCTION = re.compile(r"^\s*(\d+):\s+([a-z][a-z_0-9]*)\s*(.*?)\s*$")
BRANCH_CASE = re.compile(r"^\s*(default|\d+):\s+(\d+)\s*$")
TYPE_FIELD = re.compile(r"\$Type\.([A-Z][A-Z_0-9]+):")
TYPE_SWITCH = ["KONOHA", "SUNA", "KIRI", "KUMO", "SAMURAI", "OTO", "OBITOWAR", "SAKURA_S", "SOUND5", "JIRAIYA"]
CONSTRUCTOR = (
    "public net.narutomod.item.ItemNinjaArmor$ModelNinjaArmor(net.narutomod.item.ItemNinjaArmor$Type);"
)


def javap(path):
    return subprocess.run(["javap", "-p", "-c", str(path)], check=True, text=True, capture_output=True).stdout.splitlines()


def armor_constructor(lines, flavor):
    if flavor is None:
        return lines
    head = next(line for line in lines if re.search(r"\bclass .*ModelNinjaArmor extends", line))
    start = next(i for i, line in enumerate(lines) if line.strip() == CONSTRUCTOR)
    instructions, cases = [], {}
    for line in lines[start + 1:]:
        step = INSTRUCTION.match(line)
        case = BRANCH_CASE.match(line)
        if step:
            instructions.append((int(step[1]), step[2], step[3], line))
            if step[2] == "return":
                break
        elif case:
            cases[case[1]] = int(case[2])
    offsets = {instruction[0]: i for i, instruction in enumerate(instructions)}
    slim = [head, CONSTRUCTOR, "    Code:"]
    cursor = 0
    while cursor < len(instructions):
        _, opcode, arg, line = instructions[cursor]
        if opcode == "aload_1" and cursor + 2 < len(instructions):
            field = TYPE_FIELD.search(instructions[cursor + 1][2])
            branch = instructions[cursor + 2]
            if field and branch[1] in ("if_acmpeq", "if_acmpne"):
                taken = (field[1] == flavor) == (branch[1] == "if_acmpeq")
                cursor = offsets[int(branch[2])] if taken else cursor + 3
                continue
        if opcode == "getstatic" and "$SwitchMap$" in arg:
            if instructions[cursor + 4][1] != "tableswitch":
                raise ValueError("Unexpected model switch layout")
            key = str(TYPE_SWITCH.index(flavor) + 1) if flavor in TYPE_SWITCH else "default"
            cursor = offsets[cases[key]]
            continue
        if opcode == "goto":
            cursor = offsets[int(arg)]
            continue
        if opcode.startswith("if") or opcode.endswith("switch"):
            raise ValueError("Unresolved model branch: " + line.strip())
        slim.append(line)
        cursor += 1
    return slim


def mesh(path, flavor):
    parts, width, height = parse_lines(armor_constructor(javap(path), flavor), path)
    if not any(p.boxes for p in parts.values()):
        raise ValueError("No boxes found in " + str(path))
    return {
        "texture": [width, height],
        "parts": {
            name: {
                "parent": part.parent,
                "pos": part.pos,
                "rot": part.rot,
                "boxes": part.boxes,
            }
            for name, part in parts.items()
        },
    }


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("class_file", type=Path)
    cli.add_argument("flavors", nargs="*")
    args = cli.parse_args()
    print(json.dumps({flavor or "default": mesh(args.class_file, flavor) for flavor in args.flavors or [None]},
                     separators=(",", ":")))


if __name__ == "__main__":
    main()
