#!/usr/bin/env python3
"""
BLE Inspector & Sniffer for Digma Smartline D3 (Telink TLSR8251)
Supports primary SXR / KeepFit protocol (000056ff) and legacy 0xAB protocol (0000fff0).
Requires: pip install -r scripts/requirements.txt
"""

import asyncio
import datetime
import struct
import sys
import time

try:
    from bleak import BleakClient, BleakScanner
except ImportError:
    print(
        "Error: the 'bleak' package is not installed.\n"
        "Install dependencies with:\n"
        "    pip install -r scripts/requirements.txt",
        file=sys.stderr,
    )
    sys.exit(1)

TARGET_NAMES = ["Smartline D3", "Smartline", "Digma", "D3", "AdorHealth", "TLSR8251"]

# Primary SXR / KeepFit protocol UUIDs (000056ff)
SXR_SERVICE_UUID = "000056ff-0000-1000-8000-00805f9b34fb"
SXR_WRITE_UUID = "000033f3-0000-1000-8000-00805f9b34fb"
SXR_NOTIFY_UUID = "000033f4-0000-1000-8000-00805f9b34fb"
SXR_RAW_NOTIFY_UUID = "000033f6-0000-1000-8000-00805f9b34fb"

# Legacy vendor UUIDs (matching BleManager.kt: FFF2 = Write TX, FFF1 = Notify RX)
COMMON_WRITE_UUIDS = [
    SXR_WRITE_UUID,
    "0000fff2-0000-1000-8000-00805f9b34fb",
    "00010203-0405-0607-0809-0a0b0c0d1911",
    "6e400002-b5a3-f393-e0a9-e50e24dcca9e",
]
COMMON_NOTIFY_UUIDS = [
    SXR_NOTIFY_UUID,
    "0000fff1-0000-1000-8000-00805f9b34fb",
    "00010203-0405-0607-0809-0a0b0c0d1912",
    "6e400003-b5a3-f393-e0a9-e50e24dcca9e",
]


def calculate_checksum(data: bytearray) -> int:
    """Calculates 1-byte XOR checksum across legacy 0xAB packet payload."""
    chk = 0
    for b in data:
        chk ^= b
    return chk & 0xFF


def _sxr_frame(opcode: int) -> bytearray:
    frame = bytearray(20)
    frame[0] = opcode & 0xFF
    return frame


def build_sxr_app_id_packet(app_id: str = "com.digma.watchapp") -> bytes:
    """SXR 0x48: announce application ID to unlock watch responses."""
    frame = _sxr_frame(0x48)
    raw = app_id.encode("ascii")[:18]
    frame[1 : 1 + len(raw)] = raw
    return bytes(frame)


def build_sxr_time_sync_packet() -> bytes:
    """SXR 0x01: local wall-clock epoch (u32le) + timezone hour offset (i8)."""
    now_local = datetime.datetime.now().astimezone()
    offset_seconds = int(now_local.utcoffset().total_seconds()) if now_local.utcoffset() else 0
    local_epoch = max(0, int(time.time()) + offset_seconds)
    frame = _sxr_frame(0x01)
    struct.pack_into("<I", frame, 1, local_epoch & 0xFFFFFFFF)
    frame[5] = (offset_seconds // 3600) & 0xFF
    return bytes(frame)


def build_sxr_battery_query_packet() -> bytes:
    """SXR 0x0B: query battery percentage."""
    return bytes(_sxr_frame(0x0B))


def build_sxr_find_watch_packet(intensity: int = 0x0A) -> bytes:
    """SXR 0x04: vibrate watch to locate it."""
    frame = _sxr_frame(0x04)
    frame[1] = max(1, min(255, intensity))
    return bytes(frame)


def build_legacy_time_sync_packet() -> bytes:
    """
    Legacy 0xAB time synchronization packet:
    Header: 0xAB, Command: 0x01, Length: 0x07, Data: [YearH, YearL, Month, Day, Hour, Min, Sec], XOR
    """
    now = datetime.datetime.now()
    pkt = bytearray([
        0xAB,
        0x01,
        0x07,
        (now.year >> 8) & 0xFF,
        now.year & 0xFF,
        now.month,
        now.day,
        now.hour,
        now.minute,
        now.second,
    ])
    pkt.append(calculate_checksum(pkt[1:]))
    return bytes(pkt)


def build_legacy_find_watch_packet() -> bytes:
    """Legacy 0xAB find watch (vibrate) packet."""
    pkt = bytearray([0xAB, 0x09, 0x01, 0x01])
    pkt.append(calculate_checksum(pkt[1:]))
    return bytes(pkt)


def notification_callback(sender, data: bytearray):
    hex_str = " ".join(f"{b:02X}" for b in data)
    ascii_str = "".join(chr(b) if 32 <= b <= 126 else "." for b in data)
    timestamp = datetime.datetime.now().strftime("%H:%M:%S.%f")[:-3]
    print(f"[{timestamp}] [NOTIFY from {sender}]")
    print(f"   HEX:   {hex_str}")
    print(f"   ASCII: {ascii_str}\n")


async def scan_devices():
    print("=== Scanning for BLE devices (10 seconds)... ===")
    devices = await BleakScanner.discover(timeout=10.0, return_adv=True)
    found_target = None

    for d, adv in devices.values():
        name = d.name or adv.local_name or "Unknown"
        is_target = any(t.lower() in name.lower() for t in TARGET_NAMES)
        marker = "[TARGET FOUND]" if is_target else "  "
        print(f"{marker} {d.address} | Name: {name:<20} | RSSI: {adv.rssi} dBm")
        if is_target and not found_target:
            found_target = d.address

    return found_target


async def inspect_device(address: str):
    print(f"\n=== Connecting to {address}... ===")
    async with BleakClient(address) as client:
        if not client.is_connected:
            print("Failed to connect.")
            return

        print(f"Connected! MTU: {client.mtu_size}")
        print("\n=== Discovered Services and Characteristics ===")

        write_char = None
        notify_char = None
        raw_notify_char = None
        is_sxr = False

        for service in client.services:
            if service.uuid.lower() == SXR_SERVICE_UUID:
                is_sxr = True
            print(f"\n[Service] {service.uuid} ({service.description})")
            for char in service.characteristics:
                u = char.uuid.lower()
                props = ",".join(char.properties)
                print(f"  └── [Char] {char.uuid} ({props}) - {char.description}")
                for desc in char.descriptors:
                    print(f"        └── [Desc] {desc.uuid} ({desc.description})")

                if u in (SXR_WRITE_UUID, SXR_NOTIFY_UUID):
                    is_sxr = True
                if u == SXR_RAW_NOTIFY_UUID and ("notify" in char.properties or "indicate" in char.properties):
                    raw_notify_char = char.uuid

                if "notify" in char.properties or "indicate" in char.properties:
                    if u in COMMON_NOTIFY_UUIDS:
                        if notify_char not in COMMON_NOTIFY_UUIDS or COMMON_NOTIFY_UUIDS.index(u) < COMMON_NOTIFY_UUIDS.index(notify_char):
                            notify_char = char.uuid
                    elif not notify_char:
                        notify_char = char.uuid

                if "write-without-response" in char.properties or "write" in char.properties:
                    if u in COMMON_WRITE_UUIDS:
                        if write_char not in COMMON_WRITE_UUIDS or COMMON_WRITE_UUIDS.index(u) < COMMON_WRITE_UUIDS.index(write_char):
                            write_char = char.uuid
                    elif not write_char:
                        write_char = char.uuid

        protocol_name = "SXR / KeepFit (000056ff)" if is_sxr else "Legacy 0xAB (FFF0 / Telink)"
        print("\n==============================================")
        print(f"Detected Protocol             : {protocol_name}")
        print(f"Identified Primary Write Char : {write_char}")
        print(f"Identified Primary Notify Char: {notify_char}")
        if raw_notify_char:
            print(f"Secondary SXR Raw Notify Char : {raw_notify_char}")
        print("==============================================")

        if notify_char:
            print(f"Subscribing to notifications on {notify_char}...")
            await client.start_notify(notify_char, notification_callback)
        if raw_notify_char and raw_notify_char != notify_char:
            print(f"Subscribing to notifications on {raw_notify_char}...")
            await client.start_notify(raw_notify_char, notification_callback)

        if write_char:
            if is_sxr:
                steps = [
                    ("SXR AppId (0x48)", build_sxr_app_id_packet()),
                    ("SXR Time Sync (0x01)", build_sxr_time_sync_packet()),
                    ("SXR Battery Query (0x0B)", build_sxr_battery_query_packet()),
                    ("SXR Find Watch (0x04)", build_sxr_find_watch_packet()),
                ]
            else:
                steps = [
                    ("Legacy Time Sync (0xAB 0x01)", build_legacy_time_sync_packet()),
                    ("Legacy Find Watch (0xAB 0x09)", build_legacy_find_watch_packet()),
                ]

            for label, pkt in steps:
                print(f"TX {label}: {' '.join(f'{b:02X}' for b in pkt)}")
                await client.write_gatt_char(write_char, pkt, response=False)
                await asyncio.sleep(0.5)

        print("\nListening for incoming watch notifications for 20 seconds. Press Ctrl+C to stop...")
        try:
            await asyncio.sleep(20.0)
        except asyncio.CancelledError:
            pass

        if notify_char:
            await client.stop_notify(notify_char)
        if raw_notify_char and raw_notify_char != notify_char:
            await client.stop_notify(raw_notify_char)
        print("Disconnected cleanly.")


async def main():
    target_address = sys.argv[1] if len(sys.argv) > 1 else None
    if not target_address:
        target_address = await scan_devices()

    if target_address:
        await inspect_device(target_address)
    else:
        print("\nNo Digma Smartline D3 automatically matched. Run with specific MAC/UUID:")
        print("python scripts/ble_inspector.py XX:XX:XX:XX:XX:XX")


if __name__ == "__main__":
    try:
        asyncio.run(main())
    except KeyboardInterrupt:
        print("\nAborted by user.")
