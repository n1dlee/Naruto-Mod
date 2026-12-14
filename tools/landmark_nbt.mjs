import { readFileSync } from "node:fs";
import { gunzipSync, inflateSync } from "node:zlib";
import { join } from "node:path";

const asList = (type, items) => ({ type, items });
const entry = (type, payload) => ({ type, payload });
const compound = value => entry(10, value);
const string = value => entry(8, value);
const number = value => entry(3, value);
const byte = value => entry(1, value);
const list = (type, values) => entry(9, asList(type, values));

function writeNbt(root) {
    const chunks = [];
    const writeInt = (value, length) => {
        const bytes = Buffer.alloc(length);
        bytes.writeIntBE(value, 0, length);
        chunks.push(bytes);
    };
    function writeString(value) {
        const bytes = Buffer.from(value, "utf8");
        writeInt(bytes.length, 2);
        chunks.push(bytes);
    }
    function writeValue(type, value) {
        switch (type) {
            case 1: writeInt(value, 1); break;
            case 3: writeInt(value, 4); break;
            case 8: writeString(value); break;
            case 9:
                writeInt(value.type, 1);
                writeInt(value.items.length, 4);
                for (const sequenceItem of value.items) writeValue(value.type, sequenceItem);
                break;
            case 10:
                for (const [key, tag] of Object.entries(value)) {
                    writeInt(tag.type, 1);
                    writeString(key);
                    writeValue(tag.type, tag.payload);
                }
                writeInt(0, 1);
                break;
            default: throw new RangeError("Unsupported export tag: " + type);
        }
    }
    writeInt(10, 1);
    writeString("");
    writeValue(10, root);
    return Buffer.concat(chunks);
}

export function readNbt(buffer) {
    let cursor = 0;
    function take(length) {
        if (cursor + length > buffer.length) throw new RangeError("Truncated NBT");
        const result = buffer.subarray(cursor, cursor + length);
        cursor += length;
        return result;
    }
    const i32 = () => take(4).readInt32BE();
    const text = () => take(take(2).readUInt16BE()).toString("utf8");
    function value(type) {
        switch (type) {
            case 1: return take(1).readInt8();
            case 2: return take(2).readInt16BE();
            case 3: return i32();
            case 4: return take(8).readBigInt64BE();
            case 5: return take(4).readFloatBE();
            case 6: return take(8).readDoubleBE();
            case 7: return take(i32());
            case 8: return text();
            case 9: {
                const inner = take(1).readUInt8();
                return Array.from({ length: i32() }, () => value(inner));
            }
            case 10: {
                const object = Object.create(null);
                for (let sub = take(1).readUInt8(); sub; sub = take(1).readUInt8()) object[text()] = value(sub);
                return object;
            }
            case 11: return Array.from({ length: i32() }, i32);
            case 12: return Array.from({ length: i32() }, () => take(8).readBigInt64BE());
            default: throw new RangeError("Unsupported source tag: " + type);
        }
    }
    const type = take(1).readUInt8();
    text();
    return value(type);
}

export class Blueprint {
    constructor(size) {
        this.size = size;
        this.cells = new Map();
    }

    set(x, y, z, state, metadata) {
        if ([x, y, z].some((value, index) => !Number.isInteger(value) || value < 0 || value >= this.size[index])) {
            throw new RangeError(`Block outside template: ${x},${y},${z}`);
        }
        const id = ((y * this.size[2] + z) * this.size[0]) + x;
        this.cells.set(id, { pos: [x, y, z], state: typeof state === "string" ? block(state) : state, metadata });
    }

    fill(from, to, state) {
        for (let y = from[1]; y <= to[1]; y++) {
            for (let z = from[2]; z <= to[2]; z++) {
                for (let x = from[0]; x <= to[0]; x++) this.set(x, y, z, state);
            }
        }
    }

    finish() {
        const lookup = new Map();
        const palette = [];
        const voxels = [];
        for (const { state, pos, metadata } of this.cells.values()) {
            const properties = Object.entries(state.Properties ?? {}).sort(([a], [b]) => a.localeCompare(b));
            const key = JSON.stringify([state.Name, properties]);
            if (!lookup.has(key)) {
                lookup.set(key, palette.length);
                const tag = { Name: string(state.Name) };
                if (properties.length) tag.Properties = compound(Object.fromEntries(properties.map(([k, v]) => [k, string(v)])));
                palette.push(tag);
            }
            const voxel = { state: number(lookup.get(key)), pos: list(3, pos) };
            if (metadata) voxel.nbt = compound(metadata);
            voxels.push(voxel);
        }
        voxels.sort((a, b) => a.pos.payload.items[1] - b.pos.payload.items[1]
            || a.pos.payload.items[0] - b.pos.payload.items[0] || a.pos.payload.items[2] - b.pos.payload.items[2]);
        return writeNbt({ DataVersion: number(3465), size: list(3, this.size),
            palette: list(10, palette), blocks: list(10, voxels), entities: list(10, []) });
    }
}

export function block(name, properties) {
    return { Name: name.includes(":") ? name : "minecraft:" + name, Properties: properties };
}

export function safeSign(tag) {
    const clean = json => {
        const text = data => typeof data === "string" ? data
            : typeof data?.text === "string" ? data.text + (Array.isArray(data.extra) ? data.extra.map(text).join("") : "") : "";
        try { return JSON.stringify({ text: text(JSON.parse(json)).slice(0, 140) }); }
        catch { return '{"text":""}'; }
    };
    const side = input => compound({
        messages: list(8, Array.from({ length: 4 }, (_, index) => clean(input?.messages?.[index]))),
        color: string("black"),
        has_glowing_text: byte(0)
    });
    return { id: string(tag.id), front_text: side(tag.front_text), back_text: side(tag.back_text), is_waxed: byte(0) };
}

export class ModernRegionSource {
    constructor(world) {
        this.world = world;
        this.regions = new Map();
        this.chunks = new Map();
    }

    state(x, y, z) {
        const chunk = this.chunk(x >> 4, z >> 4);
        const section = chunk.sections.get(y >> 4);
        if (!section) return block("air");
        if (!section.data) return section.palette[0];
        const index = ((y & 15) << 8) | ((z & 15) << 4) | (x & 15);
        const slot = Math.floor(index / section.perWord);
        return section.palette[Number(section.data[slot] >> BigInt(index % section.perWord * section.bits) & section.mask)];
    }

    tile(x, y, z) {
        return this.chunk(x >> 4, z >> 4).tiles.get(`${x},${y},${z}`);
    }

    chunk(x, z) {
        const key = `${x},${z}`;
        if (this.chunks.has(key)) return this.chunks.get(key);
        const regionFile = join(this.world, "region", `r.${x >> 5}.${z >> 5}.mca`);
        if (!this.regions.has(regionFile)) this.regions.set(regionFile, readFileSync(regionFile));
        const region = this.regions.get(regionFile);
        const offset = 4096 * region.readUIntBE(((z & 31) * 32 + (x & 31)) * 4, 3);
        if (!offset) throw new Error("Missing source chunk: " + key);
        const length = region.readUInt32BE(offset);
        const compressed = region.subarray(offset + 5, offset + 4 + length);
        let raw;
        switch (region[offset + 4]) {
            case 1: raw = gunzipSync(compressed); break;
            case 2: raw = inflateSync(compressed); break;
            case 3: raw = compressed; break;
            default: throw new Error("Unsupported compression in source chunk: " + key);
        }
        const root = readNbt(raw);
        if (root.DataVersion !== 3465 || root.xPos !== x || root.zPos !== z) {
            throw new Error("Expected a Minecraft 1.20.1 source chunk at " + key);
        }
        const sections = new Map();
        for (const section of root.sections) {
            const state = section.block_states;
            if (!state?.palette?.length) continue;
            const bits = Math.max(4, Math.ceil(Math.log2(state.palette.length)));
            sections.set(section.Y, { palette: state.palette, data: state.data, bits,
                perWord: Math.floor(64 / bits), mask: (1n << BigInt(bits)) - 1n });
        }
        const tiles = new Map(root.block_entities.map(tag => [`${tag.x},${tag.y},${tag.z}`, tag]));
        const chunk = { sections, tiles };
        this.chunks.set(key, chunk);
        return chunk;
    }
}
