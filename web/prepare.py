import json
import os
import re
import shutil
import sys
from pathlib import Path
from urllib.parse import quote

out = Path(sys.argv[1])
out.mkdir(parents=True, exist_ok=True)
source = Path("verse-memory.html")
if not source.is_file():
    sys.exit("저장소 첫 화면에 원본 verse-memory.html을 올려 주세요.")
html = source.read_text(encoding="utf-8-sig")
repo = os.getenv("GITHUB_REPOSITORY", "")
branch = os.getenv("VERSE_BRANCH", "")
remote = f"https://raw.githubusercontent.com/{repo}/{quote(branch, safe='')}/verses.json" if repo and branch else ""
image = Path("13620.jpg")
if image.is_file():
    shutil.copyfile(image, out / "frame.jpg")
    html = re.sub(r"(?<=background:url\()data:image/[^)]+", "frame.jpg", html, count=1)
elif (out / "frame.jpg").exists():
    (out / "frame.jpg").unlink()

html = re.sub(r'<link\b[^>]*fonts\.googleapis\.com[^>]*>', "", html)
changes = {
    '<button data-t="add">추가</button>': '<button data-t="add">추가</button><button data-t="records">점수</button>',
    'else a.innerHTML=viewStudy();': 'else if(S.tab==="records")a.innerHTML=viewRecords();\n else a.innerHTML=viewStudy();',

    '<label for="txt">본문</label>': '<label for="topic">주제</label><input id="topic" value="${v?esc(v.topic || ""):""}"><label for="txt">본문</label>',
    'const ref=$("#ref").value.trim(),text=$("#txt").value.trim();':
        'const ref=$("#ref").value.trim(),text=$("#txt").value.trim(),topic=$("#topic").value.trim();',
    'v.ref=ref;v.text=text': 'v.ref=ref;v.text=text;v.topic=topic',
    'ref,text,box:0': 'ref,text,topic,box:0',
    '360-Math.abs(h-last))<50': '360-Math.abs(h-last))<=50',
    '[1,2].map(k=>': 't.slice(1).map((_,i)=>i+1).map(k=>',
    'addPreset(t[1],t[0]);addPreset(t[2],t[0])': 't.slice(1).forEach(ref=>addPreset(ref,t[0]))',
    '네비게이토 주제별 암송 60구절이에요. 구절을 추가한 뒤, 쓰시는 성경 번역본의 본문을 직접 입력해 주세요.':
        '구절을 추가한 뒤 쓰시는 번역본의 본문을 직접 입력해 주세요.',
    'v.box=good?Math.min(5,v.box+1):0;v.due=today()+GAP[v.box]*DAY;save();':
        'const next = new Date(today());\n next.setDate(next.getDate() + GAP[v.box = good ? Math.min(5,v.box+1) : 0]);\n v.due=next.getTime(); save();',
    'if(good&&S.level<4){S.level++;S.res=null;toast("한 단계 올라갔어요");render();return}':
        '',
    '"내일 다시 해봐요"': '"오늘 다시 복습할 수 있어요"',
    'const n=S.verses.find(v=>isDue(v)&&v.id!==skip&&S.queue);':
        'S.reviewed?.add(skip);\n const n=S.verses.find(v=>isDue(v)&&S.queue&&!S.reviewed?.has(v.id));',
    'S.queue=true;S.cur=f.id': 'if(!f)return;S.queue=true;S.reviewed=new Set();S.cur=f.id',
}
for old, new in changes.items():
    if old not in html:
        sys.exit(f"원본 HTML과 다른 부분을 발견했습니다: {old}")
    html = html.replace(old, new, 1)

csp = """<meta http-equiv="Content-Security-Policy" content="default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; connect-src https://raw.githubusercontent.com; frame-src 'none'; object-src 'none'">"""
html = html.replace("<head>", "<head>\n" + csp, 1)
css = Path("web/frame.css").read_text(encoding="utf-8")
html = html.replace("</head>", f"<style>\n{css}\n</style>\n</head>", 1)
catalog = json.loads(Path("verses.json").read_text(encoding="utf-8"))
config = json.dumps({"remote": remote, "catalog": catalog, "narration": json.loads(Path("web/narration-map.json").read_text(encoding="utf-8")), "dailyText": json.loads(Path("web/daily-text.json").read_text(encoding="utf-8"))}, ensure_ascii=False).replace("<", r"\u003c")
html = html.replace("</body>", f'<script id="verse-config" type="application/json">{config}</script>\n<script src="enhance.js"></script><script src="voice.js"></script><script src="records.js"></script>\n</body>', 1)
(out / "index.html").write_text(html, encoding="utf-8")
shutil.copyfile("web/enhance.js", out / "enhance.js")

shutil.copyfile("web/voice.js", out / "voice.js")
shutil.copytree("web/audio", out / "audio", dirs_exist_ok=True)

shutil.copyfile("web/records.js", out / "records.js")
shutil.copytree("web/armor", out / "armor", dirs_exist_ok=True)

shutil.copytree("web/narration", out / "narration", dirs_exist_ok=True)
