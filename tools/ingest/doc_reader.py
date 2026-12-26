"""Minimal pure-Python MS-CFB + MS-DOC Piece Table text extractor.

Reads .doc (Word 97-2003 Compound File Binary) files without LibreOffice/Word COM
and reconstructs the exact logical text stream in order.
"""
from __future__ import annotations

import struct
from pathlib import Path
from typing import Dict, List, Tuple

ENDOFCHAIN = 0xFFFFFFFE
FREESECT = 0xFFFFFFFF


class CFBReader:
    def __init__(self, data: bytes) -> None:
        self.data = data
        if data[:8] != b"\xd0\xcf\x11\xe0\xa1\xb1\x1a\xe1":
            raise ValueError("Not a valid CFB (.doc) file")
        sector_shift = struct.unpack_from("<H", data, 0x1E)[0]
        mini_shift = struct.unpack_from("<H", data, 0x20)[0]
        self.sector_size = 1 << sector_shift
        self.mini_sector_size = 1 << mini_shift
        num_fat = struct.unpack_from("<I", data, 0x2C)[0]
        self.first_dir_sect = struct.unpack_from("<I", data, 0x30)[0]
        self.mini_cutoff = struct.unpack_from("<I", data, 0x38)[0]
        self.first_minifat_sect = struct.unpack_from("<I", data, 0x3C)[0]
        self.num_minifat = struct.unpack_from("<I", data, 0x40)[0]
        self.first_difat_sect = struct.unpack_from("<I", data, 0x44)[0]
        self.num_difat = struct.unpack_from("<I", data, 0x48)[0]

        difat = list(struct.unpack_from("<109I", data, 0x4C))
        next_difat = self.first_difat_sect
        for _ in range(self.num_difat):
            if next_difat in (ENDOFCHAIN, FREESECT):
                break
            off = self._sect_off(next_difat)
            entries = struct.unpack_from(f"<{self.sector_size // 4}I", data, off)
            difat.extend(entries[:-1])
            next_difat = entries[-1]

        self.fat: List[int] = []
        for s in difat[:num_fat]:
            if s in (ENDOFCHAIN, FREESECT):
                continue
            off = self._sect_off(s)
            self.fat.extend(struct.unpack_from(f"<{self.sector_size // 4}I", data, off))

        dir_bytes = self._read_chain(self.first_dir_sect)
        self.entries: Dict[str, Tuple[int, int, int]] = {}
        root_start = ENDOFCHAIN
        root_size = 0
        for i in range(0, len(dir_bytes), 128):
            ent = dir_bytes[i : i + 128]
            name_len = struct.unpack_from("<H", ent, 0x40)[0]
            if name_len < 2:
                continue
            name = ent[: name_len - 2].decode("utf-16le", errors="ignore")
            obj_type = ent[0x42]
            start_sect = struct.unpack_from("<I", ent, 0x74)[0]
            size = struct.unpack_from("<Q", ent, 0x78)[0] if self.sector_size == 4096 else struct.unpack_from("<I", ent, 0x78)[0]
            if obj_type == 5:
                root_start = start_sect
                root_size = size
            elif obj_type == 2:
                self.entries[name] = (start_sect, size, obj_type)

        self.mini_fat: List[int] = []
        if self.num_minifat > 0 and self.first_minifat_sect not in (ENDOFCHAIN, FREESECT):
            mf_bytes = self._read_chain(self.first_minifat_sect)
            self.mini_fat = list(struct.unpack_from(f"<{len(mf_bytes) // 4}I", mf_bytes, 0))
        self.mini_stream = self._read_chain(root_start)[:root_size] if root_start not in (ENDOFCHAIN, FREESECT) else b""

    def _sect_off(self, sect: int) -> int:
        return (sect + 1) * self.sector_size

    def _read_chain(self, start: int) -> bytes:
        out = bytearray()
        cur = start
        seen = set()
        while cur not in (ENDOFCHAIN, FREESECT) and cur < len(self.fat) and cur not in seen:
            seen.add(cur)
            off = self._sect_off(cur)
            out.extend(self.data[off : off + self.sector_size])
            cur = self.fat[cur]
        return bytes(out)

    def _read_mini_chain(self, start: int, size: int) -> bytes:
        out = bytearray()
        cur = start
        seen = set()
        while cur not in (ENDOFCHAIN, FREESECT) and cur < len(self.mini_fat) and cur not in seen:
            seen.add(cur)
            off = cur * self.mini_sector_size
            out.extend(self.mini_stream[off : off + self.mini_sector_size])
            cur = self.mini_fat[cur]
        return bytes(out[:size])

    def read_stream(self, name: str) -> bytes:
        start, size, _ = self.entries[name]
        if size < self.mini_cutoff:
            return self._read_mini_chain(start, size)
        return self._read_chain(start)[:size]


def extract_doc_text(path: str | Path) -> str:
    """Return exact main-document text from a Word 97-2003 .doc file."""
    data = Path(path).read_bytes()
    cfb = CFBReader(data)
    word_doc = cfb.read_stream("WordDocument")
    flags = struct.unpack_from("<H", word_doc, 0x000A)[0]
    table_name = "1Table" if (flags & 0x0200) else "0Table"
    table_stream = cfb.read_stream(table_name)

    fc_clx = struct.unpack_from("<I", word_doc, 0x01A2)[0]
    lcb_clx = struct.unpack_from("<I", word_doc, 0x01A6)[0]
    clx = table_stream[fc_clx : fc_clx + lcb_clx]

    # Skip optional Prc entries (0x01), find Pcdt (0x02)
    pos = 0
    while pos < len(clx):
        clxt = clx[pos]
        if clxt == 0x01:
            cb_grpprl = struct.unpack_from("<H", clx, pos + 1)[0]
            pos += 3 + cb_grpprl
        elif clxt == 0x02:
            lcb = struct.unpack_from("<I", clx, pos + 1)[0]
            plc_pcd = clx[pos + 5 : pos + 5 + lcb]
            break
        else:
            raise ValueError(f"Unexpected CLX tag {clxt:#x} in {path}")
    else:
        raise ValueError(f"No Pcdt found in {path}")

    # PlcPcd has (n+1) CPs (4 bytes each) + n PCDs (8 bytes each)
    n = (len(plc_pcd) - 4) // 12
    cps = struct.unpack_from(f"<{n + 1}I", plc_pcd, 0)
    pcd_base = 4 * (n + 1)

    # Read ccpText (main document char count) to exclude headers/footnotes/comments
    ccp_text = struct.unpack_from("<I", word_doc, 0x004C)[0]

    chunks: List[str] = []
    remaining = ccp_text
    for i in range(n):
        cp_start, cp_end = cps[i], cps[i + 1]
        char_count = cp_end - cp_start
        if char_count <= 0 or remaining <= 0:
            break
        take = min(char_count, remaining)
        fc_raw = struct.unpack_from("<I", plc_pcd, pcd_base + i * 8 + 2)[0]
        is_compressed = bool(fc_raw & 0x40000000)
        if is_compressed:
            offset = (fc_raw & 0x3FFFFFFF) // 2
            raw_slice = word_doc[offset : offset + take]
            chunks.append(raw_slice.decode("cp1252", errors="replace"))
        else:
            offset = fc_raw & 0x3FFFFFFF
            raw_slice = word_doc[offset : offset + take * 2]
            chunks.append(raw_slice.decode("utf-16le", errors="replace"))
        remaining -= take

    full = "".join(chunks)
    # Normalize Word paragraph breaks (\r, \x07 table cell)
    full = full.replace("\r\n", "\n").replace("\r", "\n").replace("\x0b", "\n").replace("\x0c", "\n")
    return full


if __name__ == "__main__":
    import sys
    for p in sys.argv[1:]:
        print(f"===== {p} =====")
        print(extract_doc_text(p))
