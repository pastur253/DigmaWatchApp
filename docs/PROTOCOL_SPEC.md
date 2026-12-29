# Digma Smartline D3 BLE Protocol Specification

**DigmaWatchApp** supports two BLE protocols used across Digma Smartline D3 / D3B / D3S / D3L revisions (Telink TLSR8251 SoC):

1. **SXR / KeepFit (`000056ff`)** — primary protocol used on modern Digma Smartline D3 firmware (`SxrKeepFitCodec.kt`).
2. **Legacy `0xAB` / `0x5A` (`0000fff0`)** — older AdorHealth / Telink framing (`DigmaProtocolCodec.kt`).

---

## 1. Primary Protocol: SXR / KeepFit (`000056ff`)

### 1.1. GATT Service & Characteristics

| Item | UUID | Properties | Purpose |
|------|------|------------|---------|
| **Service** | `000056ff-0000-1000-8000-00805f9b34fb` | Primary | Main SXR / KeepFit service |
| **Write (TX)** | `000033f3-0000-1000-8000-00805f9b34fb` | Write / Write Without Response | Phone → Watch commands |
| **Notify (RX)** | `000033f4-0000-1000-8000-00805f9b34fb` | Notify / Indicate | Watch → Phone responses & events |
| **Raw Write (TX)** | `000033f5-0000-1000-8000-00805f9b34fb` | Write | Secondary raw channel (reserved) |
| **Raw Notify (RX)** | `000033f6-0000-1000-8000-00805f9b34fb` | Notify | Secondary raw notifications (subscribed when present) |

Standard Bluetooth SIG services (`0x180F` Battery Level `0x2A19`, `0x180D` Heart Rate Measurement `0x2A37`) are also read/subscribed when exposed.

### 1.2. Packet Framing

- Fixed **20-byte** zero-padded frames.
- `byte[0]` is the command **opcode**.
- All multi-byte integers are **little-endian**.
- No trailing XOR checksum is used in this protocol.
- Some firmware revisions (e.g., Smartline D3 `FW 36000201V3704`) reject unsupported commands (such as `0x23`) by returning frames filled with `0xFF` payload bytes (`23 FF FF FF ...`). These are decoded as `CommandError`.

### 1.3. Command Map

| Opcode | Name | Direction | Description |
|--------|------|-----------|-------------|
| `0x01` | `CMD_TIME_SYNC` | Both | `bytes[1..4]` = local wall-clock epoch (`u32le`, `utcSeconds + tzOffsetSeconds`), `byte[5]` = signed whole-hour UTC offset (`i8`). |
| `0x02` | `CMD_USER_INFO` | TX / ACK | `byte[1]` = age (`1..127`) \| gender (`0x80` male), `byte[2]` = height (cm, `50..250`), `byte[3]` = weight (kg, `20..250`), `byte[4]` = units (`0x00` metric, `0x01` imperial). |
| `0x03` | `CMD_CURRENT_SPORT` | Both | Smartwatches use 3-byte `u24le` fields: steps `[5..7]`, distance m `[8..10]`, calories `[11..13]`. Some ring revisions use 4-byte `u32le` fields (`[5..8]`, `[9..12]`, `[13..16]`). |
| `0x04` | `CMD_FIND_WATCH` | Both | `byte[1]` = vibration intensity (`0x0A` default). |
| `0x06` | `CMD_WATCH_ACTION` | RX | `byte[1]`: `1` = Find Phone, `2` = Camera Shutter, `16` = Play/Pause, `32` = Next Track, `64` = Previous Track. |
| `0x0B` | `CMD_BATTERY` | Both | RX: `byte[1]` = battery percent (`0..100`). |
| `0x0C` | `CMD_DEVICE_INFO` | Both | RX: `bytes[1..2]` = FW version (`u16le`), `bytes[3..8]` = MAC, `bytes[9..10]` = CID (`u16le`), `bytes[11..12]` = DID (`u16le`). |
| `0x10` | `CMD_ACTIVITY_HISTORY` | Both | TX: `byte[1]` = `dayOffset` (`0` = today, `1` = yesterday). RX: `bytes[1..4]` = base epoch, `bytes[5..19]` = 15× 1-minute step samples. |
| `0x12` | `CMD_NOTIFICATION` | TX / ACK | Multi-frame UTF-8 push (20 bytes/frame): Frame 1 header `[0x12, totalFrames, 0x01, 0x00, category, uid[0..3]]`; Frame 2 title `[0x12, totalFrames, 0x02, titleUtf8(<=17)]`; Frames 3..N body `[0x12, totalFrames, seq, chunkUtf8(<=17)]`. |
| `0x14` | `CMD_HEART_RATE_START` | Both | Start live HR: `bytes[1..4]` = duration `u32le` (default `0xB4` = 180s), `byte[5]` = mode (`0` = default SXR SDK, `1` = alternate). RX carries live BPM (either `[5]` or `[6]` for status-prefixed timestamp frames). |
| `0x15` | `CMD_HEART_RATE_STOP` | TX / ACK | `byte[5]` = mode (`0` default, `1` alternate). |
| `0x16` | `CMD_HEART_RATE_HISTORY` | Both | TX: `byte[1]` = `dayOffset` (`0` = today, `1` = yesterday). RX: `0xF0` header, `0xAA` index, `0xA0` data block (`bytes[2..5]` base epoch, skip `bytes[6..7]` metadata, 2 averaged BPM values from `bytes[8..13]` and `bytes[14..19]`), `0xFF` end marker. |
| `0x19` | `CMD_AUTO_HEART` | TX / ACK | Auto HR schedule (official SXR layout): `byte[1..2]` = start HH:MM (`00:00`), `byte[3..4]` = end HH:MM (`23:59` = `17 3B`), `byte[5]` = enabled (`1`/`0`), `byte[6]` = interval in minutes (`5..240`), `byte[7]` = `0x01`. |
| `0x1A` | `CMD_GOAL` | TX / ACK | Daily step goal: `bytes[1..4]` = step goal (`u32le`, `1000..100000`). |
| `0x20` | `CMD_BAND_FUNCTION` | Both | RX: capability bitmask (`bytes[1..]`). |
| `0x23` | `CMD_SENSOR_MODE` | TX / ACK | Combined PPG mode: `byte[1]` = `0` (stop), `1` (BP+HR+SpO2+Fatigue, default SXR `setBloodPressureMode`), `2` (SpO2 mode). |
| `0x24` | `CMD_COMBINED_SENSOR` | RX | `[1]` HR, `[2]` systolic, `[3]` diastolic, `[4]` SpO2, `[5]` fatigue, `[6]` stress, `[7]` blood sugar (`mmol/L × 10`), `[8]` HRV. |
| `0x27` | `CMD_HR_COMPLETE` | RX | Heart rate measurement complete (optional final BPM). |
| `0x28` | `CMD_SPO2_COMPLETE` | RX | SpO2 measurement complete ACK. |
| `0x3A` | `CMD_KEEPALIVE` | TX / ACK | Sent every 15 seconds while connected. |
| `0x3E` | `CMD_SPO2_MODE` | Both | Alternative SpO2 start/stop (`byte[1]` = `1` start / `0` stop). RX may carry SpO2 percent (`80..100`) or `0xFF` rejection payload. |
| `0x3F` | `CMD_SPO2_RESULT` | RX | `byte[1]` = SpO2 percent (`80..100`). |
| `0x40` | `CMD_OXYGEN_HISTORY` | Both | TX: `byte[1]` = `dayOffset`. RX: `bytes[1..4]` = base epoch, `bytes[5..19]` = 15× 1-minute SpO2 samples. |
| `0x48` | `CMD_APP_ID` | TX | ASCII app identifier (up to 18 bytes in `bytes[1..18]`, e.g. `com.digma.watchapp`). Required by some firmwares before replying to queries. |
| `0x4B` | `CMD_BIND_INFO` | Both | Bind handshake: `action` in `byte[1]` (`0` = INIT, `1` = APP_START, `2` = ACK, `4` = SUCCESS). |
| `0x51` | `CMD_STEP_COUNTER` | RX | Cumulative step counter (`bytes[1..4]` `u32le`). Triggers `0x03` refresh (throttled to 5s). |
| `0x55` | `CMD_ADV_SENSOR_HISTORY` | Both | TX: `byte[1]` = `dayOffset`. RX: `bytes[1..4]` = base epoch, 3× 5-byte records (`systolic`, `diastolic`, `bloodSugarRaw`, `stress`, `hrv`) spaced 15 minutes apart. |
| `0xF6` | `CMD_FIRMWARE_VERSION` | RX | Raw firmware number (`bytes[4..5]` `u16le`). |

---

## 2. Legacy Protocol: `0xAB` / `0x5A` (`0000fff0`)

### 2.1. GATT Service & Characteristics

| Item | UUID | Properties | Purpose |
|------|------|------------|---------|
| **Service** | `0000fff0-0000-1000-8000-00805f9b34fb` *(or vendor `00010203...`)* | Primary | Legacy watch service |
| **Write (TX)** | `0000fff2-0000-1000-8000-00805f9b34fb` | Write Without Response, Write | Phone → Watch commands |
| **Notify (RX)** | `0000fff1-0000-1000-8000-00805f9b34fb` | Notify, Indicate | Watch → Phone notifications |

> **Note:** Previous revisions of this document swapped `FFF1` and `FFF2`. `BleManager.kt` uses `FFF2` for Write (TX) and `FFF1` for Notify (RX). Use the built-in **TX ⇄ RX** swap button in the diagnostics console if a firmware revision inverts them.

### 2.2. Packet Framing

```
+------------+------------+---------------+--------------------+------------+
| Header (1B)| Cmd ID (1B)| Length (1B)   | Payload (0..N B)   | Checksum(1)|
| 0xAB / 0x5A| [0x01..FF] | N (data size) | Data bytes         | XOR        |
+------------+------------+---------------+--------------------+------------+
```

```kotlin
fun calculateChecksum(bytes: ByteArray, offset: Int = 1, length: Int = bytes.size - 2): Byte {
    var chk = 0
    for (i in offset until (offset + length)) {
        chk = chk xor (bytes[i].toInt() and 0xFF)
    }
    return (chk and 0xFF).toByte()
}
```

### 2.3. Command Map

- **Time Sync (`0x01`)**: `[0xAB, 0x01, 0x07, YearH, YearL, Month, Day, Hour, Min, Sec, Checksum]` (short variant: `len=0x06`, `Year%100`).
- **Find Watch (`0x09`)**: `[0xAB, 0x09, 0x01, 0x01, 0x08]` (Lefun variant: `[0xAB, 0x04, 0x09, 0x90]`).
- **Heart Rate (`0x31`)**: `[0xAB, 0x31, 0x01, 1=Start/0=Stop, Checksum]`. RX: `[Header, 0x31, 0x02, HR, SpO2, Checksum]`.
- **Activity (`0x51`)**: `[0xAB, 0x51, 0x00, Checksum]`. RX: steps (4B), calories (2B), distance (2B).
- **Notification (`0x72`)**: `[0xAB, 0x72, Len, Type, TitleLen, TitleUtf8..., BodyLen, BodyUtf8..., Checksum]`.
  - `Type`: `0x01` Call, `0x02` Missed Call, `0x03` SMS, `0x04` App Message.
- **Battery (`0x91`)**: `[0xAB, 0x91, 0x00, Checksum]`. RX: `[Header, 0x91, Len, Battery%, ..., Checksum]`.
- **Watch Event (`0xFE`)**: RX `0x01` Find Phone, `0x02` Play/Pause, `0x03` Next Track, `0x04` Previous Track, `0x05` Camera Shutter.
