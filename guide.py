"""Подготовка компактной телепрограммы для Android TV. Только стандартная библиотека."""
import gzip
import io
import json
import logging
import os
import time
import urllib.request
import xml.etree.ElementTree as ET
from datetime import datetime
from pathlib import Path


SOURCE = "https://iptvx.one/EPG_LITE"
HOUR = 3600_000


def timestamp(value):
    fields = value.strip().split()
    date = fields[0]
    zone = fields[1] if len(fields) > 1 else "+0000"
    if len(date) == 12:
        date += "00"
    return int(datetime.strptime(date + zone, "%Y%m%d%H%M%S%z").timestamp()) * 1000


def extract(stream, wanted, now):
    """XMLTV может быть как gzip-архивом, так и уже распакованным HTTP-ответом."""
    data = io.BufferedReader(stream)
    if data.peek(2).startswith(b"\x1f\x8b"):
        data = gzip.GzipFile(fileobj=data)
    channels = {}
    events = ET.iterparse(data, events=("start", "end"))
    _, root = next(events)
    for event, elem in events:
        if event != "end" or elem.tag not in ("channel", "programme"):
            continue
        code = elem.get("channel")
        if elem.tag == "programme" and code in wanted:
            title = (elem.findtext("title") or "").strip()
            try:
                start = timestamp(elem.get("start", ""))
                stop = timestamp(elem.get("stop", ""))
            except (ValueError, IndexError, OverflowError):
                pass
            else:
                if title and start < stop and stop > now - 3 * HOUR and start < now + 30 * HOUR:
                    channels.setdefault(code, []).append([start, stop, title])
        # Не держим в памяти описания сотен тысяч передач.
        root.clear()
    for items in channels.values():
        items.sort()
    if not any(start <= now < stop for items in channels.values() for start, stop, _ in items):
        raise ValueError("В XMLTV нет текущих передач для нашего списка")
    return {"updated": now, "channels": channels}


def refresh(directory):
    catalog = json.loads((directory / "channels.json").read_text(encoding="utf-8-sig"))
    wanted = {c["epg"] for c in catalog if c.get("epg")}
    request = urllib.request.Request(SOURCE, headers={"User-Agent": "RusskoeTV/1.12"})
    with urllib.request.urlopen(request, timeout=60) as response:
        guide = extract(response, wanted, int(time.time() * 1000))
    temporary = directory / "epg.tmp"
    temporary.write_text(json.dumps(guide, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    os.replace(temporary, directory / "epg.json")
    logging.info("Загружена телепрограмма для %d каналов", len(guide["channels"]))


def run(directory):
    while True:
        try:
            refresh(Path(directory))
        except Exception:
            logging.exception("Сохраняем предыдущую программу, повтор через 5 минут")
            time.sleep(300)
        else:
            time.sleep(3 * 3600)
