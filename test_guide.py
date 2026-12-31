import gzip
import io
import json
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import guide


NOW = 1735689600000  # 2025-01-01 00:00 UTC
XML = """<tv>
<programme channel="muztv" start="20250101033000 +0300" stop="20250101040000 +0300"><title>Позже</title></programme>
<programme channel="muztv" start="20250101030000 +0300" stop="20250101033000 +0300"><title> Хиты &amp; джаз </title></programme>
<programme channel="muztv" start="bad" stop="20250101033000 +0300"><title>Ошибка</title></programme>
<programme channel="muztv" start="20250101030000 +0300" stop="20250101020000 +0300"><title>Назад</title></programme>
<programme channel="other" start="202501010000" stop="202501010030"><title>Другое</title></programme>
</tv>""".encode()


class GuideTests(unittest.TestCase):
    def test_timezone_order_and_filter(self):
        for data in (XML, gzip.compress(XML)):
            guide_data = guide.extract(io.BytesIO(data), {"muztv"}, NOW)
            self.assertEqual(guide_data["channels"], {"muztv": [
                [NOW, NOW + 1800000, "Хиты & джаз"],
                [NOW + 1800000, NOW + 3600000, "Позже"],
            ]})

    def test_expired_or_missing(self):
        for now in (NOW - 1, NOW + guide.HOUR):
            with self.assertRaises(ValueError):
                guide.extract(io.BytesIO(XML), {"muztv"}, now)
        with self.assertRaises(ValueError):
            guide.extract(io.BytesIO(XML), {"unknown"}, NOW)

    def test_bad_refresh_keeps_cache(self):
        with TemporaryDirectory() as path:
            directory = Path(path)
            (directory / "channels.json").write_text('[{"epg":"muztv"}]')
            target = directory / "epg.json"
            target.write_bytes(b"old")
            with patch("guide.urllib.request.urlopen", return_value=io.BytesIO(b"<tv/>")):
                with self.assertRaises(ValueError):
                    guide.refresh(directory)
            self.assertEqual(target.read_bytes(), b"old")

    def test_catalog(self):
        root = Path(__file__).parent / "app/src/main/assets"
        rows = json.loads((root / "channels.json").read_text(encoding="utf-8"))
        self.assertEqual(len({c["id"] for c in rows}), len(rows))
        for row in rows:
            self.assertTrue(row["name"])
            self.assertNotEqual(bool(row.get("url")), bool(row.get("rutube")), row["id"])
            self.assertTrue((root / row["logo"]).is_file(), row["name"])
