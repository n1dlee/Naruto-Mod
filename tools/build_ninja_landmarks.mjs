import { mkdirSync, writeFileSync } from "node:fs";
import { join, resolve } from "node:path";
import { gzipSync } from "node:zlib";
import { Blueprint, ModernRegionSource, block, safeSign } from "./landmark_nbt.mjs";

const output = resolve("src/main/resources/data/narutomod");
const air = block("air");
const base = block("deepslate_bricks");
const beam = block("polished_basalt", { axis: "y" });
const wall = block("gray_concrete");
const plaster = block("light_gray_concrete");
const black = block("polished_blackstone_bricks");
const brick = block("cracked_deepslate_bricks");
const wet = block("water", { level: "0" });
const copper = block("waxed_exposed_cut_copper");
const oldCopper = block("waxed_oxidized_cut_copper");
const rust = block("waxed_weathered_cut_copper");
const lamp = block("sea_lantern");
const window = block("cyan_stained_glass");
const roofFence = block("iron_bars", { north: "true", south: "true", east: "true", west: "true", waterlogged: "false" });

function publish(name, blueprint, anchors, origin) {
    const templates = join(output, "structures", "landmarks");
    const descriptors = join(output, "landmarks");
    mkdirSync(templates, { recursive: true });
    mkdirSync(descriptors, { recursive: true });
    writeFileSync(join(templates, name + ".nbt"), gzipSync(blueprint.finish()));
    writeFileSync(join(descriptors, name + ".json"), JSON.stringify({
        template: "narutomod:landmarks/" + name, size: blueprint.size, origin, anchors
    }, null, 2) + "\n");
}

function piers(plan, from, to, spacing) {
    for (let x = from[0]; x <= to[0]; x += spacing) {
        for (let z = from[2]; z <= to[2]; z += spacing) {
            plan.fill([x, 0, z], [x + 1, 7, z + 1], beam);
        }
    }
}

function paintedDeck(plan, from, to) {
    plan.fill(from, to, base);
    for (let x = from[0]; x <= to[0]; x++) {
        for (let z = from[2]; z <= to[2]; z++) {
            if ((x * 17 + z * 13) % 11 < 2) plan.set(x, from[1], z, brick);
        }
    }
}

function canal(plan) {
    plan.fill([5, 2, 25], [62, 2, 31], base);
    plan.fill([5, 3, 25], [62, 6, 31], wet);
    plan.fill([5, 7, 25], [62, 8, 31], air);
    for (const z of [24, 32]) {
        plan.fill([4, 2, z], [63, 7, z], base);
        plan.fill([4, 8, z], [63, 8, z], black);
        for (let x = 6; x <= 62; x += 4) plan.set(x, 7, z, lamp);
    }
    for (const x of [4, 63]) plan.fill([x, 2, 25], [x, 8, 31], base);
}

function bridge(plan, x, z0, z1) {
    plan.fill([x - 2, 8, z0], [x + 2, 8, z1], black);
    plan.fill([x - 1, 8, z0], [x + 1, 8, z1], block("polished_deepslate"));
    for (const edge of [x - 2, x + 2]) for (let z = z0 + 1; z < z1; z++) {
        plan.set(edge, 9, z, z % 4 === 0 ? oldCopper : roofFence);
    }
}

function tower(plan, footprint, style) {
    const [x0, z0, x1, z1] = footprint;
    const { top, metal } = style;
    plan.fill([x0, 7, z0], [x1, 8, z1], base);
    piers(plan, [x0 + 1, 0, z0 + 1], [x1 - 2, 7, z1 - 2], 5);
    plan.fill([x0 + 1, 9, z0 + 1], [x1 - 1, top, z1 - 1], air);
    for (let y = 9; y <= top; y++) towerShell(plan, footprint, y);
    const center = Math.floor((x0 + x1) / 2);
    plan.fill([center - 1, 9, z1], [center + 1, 11, z1], air);
    plan.fill([center - 2, 12, z1 + 1], [center + 2, 12, z1 + 1], black);
    for (let y = 15; y < top; y += 6) {
        plan.fill([x0 + 1, y, z0 + 1], [x1 - 1, y, z1 - 1], base);
        plan.set(x1 - 1, y, z0 + 2, air);
        plan.set(x0 + 2, y - 1, z0 + 2, lamp);
    }
    plan.fill([x1 - 1, 9, z0 + 2], [x1 - 1, top + 1, z0 + 2], block("ladder", { facing: "west", waterlogged: "false" }));
    plan.fill([x0 + 1, top + 1, z0 + 1], [x1 - 1, top + 1, z1 - 1], black);
    plan.set(x1 - 1, top + 1, z0 + 2, block("ladder", { facing: "west", waterlogged: "false" }));
    tank(plan, [center, top + 2, z0 + 3], metal);
}

function towerShell(plan, footprint, y) {
    const [x0, z0, x1, z1] = footprint;
    const ring = y % 6 === 2 || y % 6 === 3;
    for (let x = x0; x <= x1; x++) {
        const column = x === x0 || x === x1 || x % 4 === 0;
        for (const z of [z0, z1]) plan.set(x, y, z, column ? beam : ring ? window : y % 6 === 0 ? black : wall);
    }
    for (let z = z0 + 1; z < z1; z++) {
        for (const x of [x0, x1]) plan.set(x, y, z, z % 4 === 0 ? beam : ring ? window : plaster);
    }
}

function tank(plan, origin, metal) {
    const [x, y, z] = origin;
    plan.fill([x - 1, y, z - 1], [x + 1, y + 4, z + 1], metal);
    plan.fill([x - 2, y + 1, z], [x + 2, y + 3, z], metal);
    plan.fill([x, y + 1, z - 2], [x, y + 3, z + 2], metal);
    plan.set(x, y + 5, z, black);
    plan.set(x, y + 6, z, block("lightning_rod", { facing: "up", powered: "false", waterlogged: "false" }));
}

function corePlaza(plan) {
    paintedDeck(plan, [19, 8, 34], [49, 8, 53]);
    plan.fill([28, 8, 40], [40, 8, 47], block("polished_deepslate"));
    for (let x = 28; x <= 40; x++) {
        plan.set(x, 8, 40, copper);
        plan.set(x, 8, 47, oldCopper);
    }
    for (const x of [21, 47]) for (const z of [36, 50]) {
        plan.fill([x, 9, z], [x + 1, 12, z + 1], beam);
        plan.fill([x, 13, z], [x + 1, 13, z + 1], lamp);
        plan.fill([x, 14, z], [x + 1, 14, z + 1], black);
    }
}

function pipes(plan) {
    plan.fill([15, 16, 15], [47, 16, 15], copper);
    plan.fill([15, 17, 15], [47, 17, 15], rust);
    for (let x = 16; x <= 47; x += 4) plan.fill([x, 16, 14], [x, 18, 16], oldCopper);
    for (const x of [12, 57]) {
        plan.fill([x, 13, 20], [x, 13, 36], oldCopper);
        plan.fill([x + 1, 13, 20], [x + 1, 13, 36], rust);
        for (const z of [22, 25, 32, 35]) plan.fill([x - 1, 12, z], [x + 2, 14, z], black);
    }
}

function hiddenRain() {
    const plan = new Blueprint([68, 46, 60]);
    for (const [a, b] of [
        [[6, 8, 5], [61, 8, 23]],
        [[6, 8, 33], [61, 8, 53]],
        [[31, 8, 53], [37, 8, 58]],
        [[27, 8, 1], [38, 8, 5]]
    ]) {
        paintedDeck(plan, a, b);
        piers(plan, [a[0] + 1, 0, a[2] + 1], [b[0] - 1, 7, b[2] - 1], 6);
    }
    canal(plan);
    bridge(plan, 16, 23, 33);
    bridge(plan, 51, 23, 33);
    tower(plan, [7, 7, 19, 20], { top: 30, metal: oldCopper });
    tower(plan, [25, 6, 40, 20], { top: 36, metal: copper });
    tower(plan, [46, 7, 58, 20], { top: 32, metal: rust });
    tower(plan, [7, 38, 16, 50], { top: 25, metal: copper });
    tower(plan, [51, 38, 60, 50], { top: 25, metal: oldCopper });
    pipes(plan);
    corePlaza(plan);
    for (const x of [30, 38]) {
        plan.fill([x, 9, 55], [x, 14, 55], beam);
        plan.set(x, 14, 55, lamp);
    }
    plan.fill([30, 15, 55], [38, 15, 55], black);
    plan.fill([31, 16, 55], [37, 16, 55], copper);
    plan.fill([27, 9, 8], [38, 9, 9], black);
    plan.fill([30, 10, 8], [35, 10, 8], rust);
    plan.set(32, 10, 9, lamp);
    plan.set(33, 10, 9, lamp);
    publish("hidden_rain", plan, {
        entrance: [34, 9, 57],
        encounter: [34, 9, 44],
        konan: [28, 9, 39],
        deva: [40, 9, 39],
        relay_room: [33, 9, 13]
    }, "Naruto-Mod original");
}

function hiddenLeaf(sourcePath) {
    const world = new ModernRegionSource(sourcePath);
    const from = [476, 80, -1228];
    const size = [46, 34, 38];
    const plan = new Blueprint(size);
    const mechanical = /(?:command_block|spawner|structure_block|structure_void|jigsaw|barrier|^minecraft:light$)/;
    const empty = /^(?:minecraft:)(?:air|cave_air|void_air)$/;
    for (let z = 0; z < size[2]; z++) for (let x = 0; x < size[0]; x++) {
        const wx = from[0] + x, wz = from[2] + z;
        const column = Array.from({ length: size[1] }, (_, y) => world.state(wx, from[1] + y, wz));
        const roof = column.findLastIndex(voxel => !empty.test(voxel.Name) && !mechanical.test(voxel.Name));
        const clearTo = roof < 12 ? Math.min(size[1] - 1, roof + 4) : roof;
        for (let y = 0; y <= clearTo; y++) {
            const voxel = column[y];
            const name = voxel.Name;
            if (!name.startsWith("minecraft:")) throw new Error("Non-vanilla landmark block: " + name);
            if (mechanical.test(name) || empty.test(name)) {
                plan.set(x, y, z, air);
                continue;
            }
            const tag = world.tile(wx, from[1] + y, wz);
            const sign = tag && /^(?:minecraft:)(?:sign|hanging_sign)$/.test(tag.id) ? safeSign(tag) : undefined;
            plan.set(x, y, z, voxel, sign);
        }
    }
    publish("hidden_leaf_market", plan, {
        entrance: [22, 8, 2],
        street: [22, 9, 20],
        weapon_shop_sign: [19, 11, 11],
        jutsu_shop_sign: [18, 13, 25]
    }, "ShinobiCraftMap-PT-BR 1ronkk — local user copy, 1.20.1, xyz 476 80 -1228");
}

hiddenRain();
const index = process.argv.indexOf("--leaf-world");
if (index >= 0) {
    if (!process.argv[index + 1]) throw new Error("Pass a local copy of the source world to --leaf-world");
    hiddenLeaf(resolve(process.argv[index + 1]));
}
