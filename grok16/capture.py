"""Capture Kinako UI evidence on a dedicated disposable emulator."""
import os, subprocess as sp, pathlib, re, time, wave, math, array, xml.etree.ElementTree as ET

out = pathlib.Path("evidence")
out.mkdir(exist_ok=True)
pkg = "com.example.music"
serial = os.environ.get("ANDROID_SERIAL") or sp.check_output(["adb", "get-serialno"], text=True).strip()
if not re.fullmatch(r"emulator-[0-9]+", serial):
    raise SystemExit("Use a dedicated disposable Android emulator only")


def adb(*a):
    return sp.check_output(["adb", "-s", serial, *a], timeout=60)


def sh(*a):
    return adb("shell", *map(str, a)).decode(errors="replace")


def seed():
    root = "/sdcard/Music/KinakoFixture"
    sh("mkdir", "-p", root)
    lines = ["沿着街道慢慢走", "A long line for layout and wrapping tests", "夜色落在安靜嘅窗邊"]
    for n in range(3):
        name = "KinakoDemo" + str(n + 1)
        album = "Kinako Album " + str(n + 1)
        with wave.open("/tmp/" + name + ".wav", "wb") as w:
            w.setparams((1, 2, 22050, 0, "NONE", "NONE"))
            for sec in range(24):
                freq = (100, 1000, 8000)[(sec // 4 + n) % 3]
                w.writeframes(array.array("h", (int(2800 * math.sin(2 * math.pi * freq * j / 22050)) for j in range(22050))).tobytes())
        lrc = []
        for i in range(24):
            lrc.append("[%02d:%02d.00]<%02d:%02d.00>%s\n" % (i // 4, (i * 2) % 60, i // 4, (i * 2) % 60, lines[i % 3]))
        pathlib.Path("/tmp/" + name + ".lrc").write_text("".join(lrc), encoding="utf-8")
        pathlib.Path("/tmp/" + name + ".txt").write_text(album, encoding="utf-8")
        for ext in (".lrc", ".wav"):
            adb("push", "/tmp/" + name + ext, root + "/" + name + ext)
        sh("am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE", "-d", "file://" + root + "/" + name + ".wav")
    time.sleep(4)


def tree():
    sh("uiautomator", "dump", "/sdcard/kinako_ui.xml")
    return ET.fromstring(adb("exec-out", "cat", "/sdcard/kinako_ui.xml"))


def find(pattern, seconds=16):
    deadline = time.monotonic() + seconds
    last = None
    while time.monotonic() < deadline:
        try:
            hits = []
            for el in tree().iter("node"):
                if el.get("package") not in (pkg, None, ""):
                    if el.get("package") != pkg:
                        continue
                blob_ok = any(re.search(pattern, el.get(k, "") or "") for k in ["text", "content-desc"])
                if not blob_ok:
                    continue
                nums = list(map(int, re.findall(r"\d+", el.get("bounds", ""))))
                if len(nums) != 4:
                    continue
                x, y, r, b = nums
                if r > x and b > y:
                    hits.append(((r - x) * (b - y), (x + r) // 2, (y + b) // 2))
            if hits:
                return min(hits)[1:]
        except (ET.ParseError, sp.SubprocessError, ValueError) as exc:
            last = exc
        time.sleep(0.6)
    raise RuntimeError("Missing app semantics " + pattern + ("" if last is None else f" ({last})"))


def tap(p):
    sh("input", "tap", *find(p))
    time.sleep(1.1)


def snap(name):
    png = adb("exec-out", "screencap", "-p")
    if not png.startswith(b"\x89PNG") or len(png) < 3000:
        raise ValueError("Invalid screenshot " + name)
    (out / (name + ".png")).write_bytes(png)


def home():
    sh("am", "force-stop", pkg)
    sh("am", "start", "-W", "-n", pkg + "/.MainActivity")
    find("设置|設定|Settings")
    time.sleep(1)


def play():
    home()
    tap("随机播放全部|隨機播放全部")
    find("切换歌词视图|切換歌詞視圖")


def run():
    sh("pm", "grant", pkg, "android.permission.READ_MEDIA_AUDIO")
    sh("pm", "grant", pkg, "android.permission.POST_NOTIFICATIONS")
    seed()
    failures = []
    tasks = [
        ("01-home", lambda: (home(), snap("01-home"))),
        ("02-library", lambda: (home(), tap("^曲库$|^曲庫$"), find("搜索歌曲|搜尋歌曲"), snap("02-library"))),
        ("03-albums", lambda: (home(), tap("^专辑$|^專輯$"), find("搜索专辑|搜尋專輯"), snap("03-albums"))),
        ("04-album-detail", lambda: (home(), tap("^专辑$|^專輯$"), tap("Kinako|专辑|專輯|Demo"), time.sleep(1), snap("04-album-detail"))),
        ("05-now-playing", lambda: (play(), snap("05-now-playing"))),
        ("06-live-lyrics", lambda: (play(), tap("切换歌词视图|切換歌詞視圖"), time.sleep(2), snap("06-live-lyrics"))),
        ("07-spectrum", lambda: (play(), tap("^频谱$|^頻譜$"), time.sleep(2.5), snap("07-spectrum"))),
        ("08-queue", lambda: (play(), tap("播放队列|播放隊列"), find("清空队列|關閉隊列|关闭队列"), snap("08-queue"))),
        ("09-practice", lambda: (play(), tap("更多"), tap("书签与练习|書籤與練習"), find("添加当前书签|書籤與練習|书签与练习"), snap("09-practice"))),
        ("10-settings", lambda: (home(), tap("设置|設定"), find("外观与动态|外觀與動態|搜索设置|搜尋設定"), snap("10-settings"))),
        ("11-appearance", lambda: (home(), tap("设置|設定"), tap("外观与动态|外觀與動態"), find("界面语言|介面語言|主题|主題"), snap("11-appearance"))),
        ("12-lyrics-settings", lambda: (home(), tap("设置|設定"), tap("^歌词$|^歌詞$"), find("自动搜寻歌词|自動搜尋歌詞|歌词偏移"), snap("12-lyrics-settings"))),
        ("13-audio-settings", lambda: (home(), tap("设置|設定"), tap("音质与输出|音質與輸出"), find("音质|音質|输出|輸出"), snap("13-audio-settings"))),
        ("14-discovery", lambda: (home(), tap("探索"), find("统一搜索|統一搜尋|探索未开启|探索未開啟"), snap("14-discovery"))),
        ("15-search", lambda: (home(), tap("^曲库$|^曲庫$"), tap("搜索歌曲|搜尋歌曲"), sh("input", "text", "Kinako"), time.sleep(1), snap("15-search"))),
    ]
    for name, task in tasks:
        try:
            task()
        except Exception as exc:
            failures.append(f"{name}: {exc}")
            print(name, exc, flush=True)
            try:
                snap("diagnostic-" + name)
            except Exception:
                pass
    (out / "errors.txt").write_text("\n".join(failures), encoding="utf-8")
    if failures:
        raise SystemExit(1)


if __name__ == "__main__":
    run()
