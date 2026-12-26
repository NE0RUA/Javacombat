"""JavaCombat teacher corpus ingestion pipeline.

Parses ALL review materials in `f:/Gemini-work/javacombat/复习资料-to student/`:
  - 1.docx - 10.docx (including all embedded media in 4.docx - 9.docx)
  - 11.doc, 12.doc (via MS-DOC Piece Table extractor + verified answer table)
  - 单元测试/*.pdf (9 unit tests x 15 questions = 135) aligned with 单元测试答案.doc
  - 单元实训/*.pdf (9 unit lab guides) + 单元实训参考答案/chapter*/*.java (54 files)

Outputs inside `javacombat-studio/data/`:
  - question-bank.json
  - papers.json
  - labs.json
  - media/*
  - ingest-report.json
"""
from __future__ import annotations

import glob
import hashlib
import json
import os
import re
import sys
import zipfile
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

import pymupdf

SCRIPT_DIR = Path(__file__).resolve().parent
STUDIO_DIR = SCRIPT_DIR.parent.parent
WORKSPACE_ROOT = STUDIO_DIR.parent
CORPUS_DIR = WORKSPACE_ROOT / "复习资料-to student"
DATA_DIR = STUDIO_DIR / "data"
MEDIA_DIR = DATA_DIR / "media"

sys.path.insert(0, str(SCRIPT_DIR))
from doc_reader import extract_doc_text
from doc11_12_answers import DOC11_ANSWERS, DOC12_ANSWERS

W_NS = "{http://schemas.openxmlformats.org/wordprocessingml/2006/main}"
A_NS = "{http://schemas.openxmlformats.org/drawingml/2006/main}"
R_NS = "{http://schemas.openxmlformats.org/officeDocument/2006/relationships}"
V_NS = "{urn:schemas-microsoft-com:vml}"

# Curated fallback answers/keywords for short-answer items in 1.docx-3.docx that lack inline model text
SHORT_ANSWER_CURATED = {
    "JDBC事务": {
        "keywords": ["setAutoCommit", "commit", "rollback", "异常", "连接"],
        "model": "JDBC 事务处理步骤：① 获取 Connection 连接对象；② 调用 conn.setAutoCommit(false) 关闭自动提交，开启事务；③ 执行多条 SQL 语句；④ 全部成功时调用 conn.commit() 提交事务；⑤ 在 catch 中发生异常时调用 conn.rollback() 回滚事务；⑥ 最后关闭资源。",
    },
    "重写和重载": {
        "keywords": ["继承", "父类", "同一个类", "参数列表", "返回值"],
        "model": "① 发生范围：重载（Overload）在同一类中，重写（Override）在父子类之间；② 参数列表：重载必须不同（个数/类型/顺序），重写必须完全相同；③ 返回值与权限：重载无强制要求，重写返回值须兼容且访问权限不能比父类更严格，不能抛出更宽泛受检异常。",
    },
    "抽象类和接口": {
        "keywords": ["abstract", "interface", "多实现", "单继承", "常量", "构造方法"],
        "model": "① 关键字：abstract class vs interface；② 继承/实现：类只能单继承一个抽象类，但可多实现多个接口；③ 成员：抽象类可有普通变量、构造方法与非抽象方法，接口变量默认 public static final 常量、无构造方法；④ 设计意图：抽象类表示 is-a，接口表示规范/has-capability。",
    },
    "JDBC─ODBC": {
        "keywords": ["桥接", "驱动", "Connection", "数据源", "SQL"],
        "model": "① 加载 JDBC-ODBC 桥接驱动（Class.forName(\"sun.jdbc.odbc.JdbcOdbcDriver\")）；② 配置 ODBC 数据源并通过 DriverManager.getConnection(...) 建立连接；③ 创建 Statement 执行 SQL 并处理 ResultSet，最后关闭资源。",
    },
    "Java程序的结构": {
        "keywords": ["package", "import", "class", "main", "方法"],
        "model": "典型 Java 源文件结构：① 可选的 package 包声明语句（第一条有效语句）；② 零或多个 import 导包语句；③ 一个或多个类/接口定义（至多一个 public 类，且类名须与文件名一致）；④ 入口类包含 public static void main(String[] args) 方法及属性/成员方法。",
    },
    "访问限制修饰符": {
        "keywords": ["public", "protected", "default", "private", "权限"],
        "model": "Java 的四种访问修饰符按权限从高到低依次为：public（所有类可见） > protected（同包及不同包子类可见） > 默认/friendly（不写修饰符，仅同包可见） > private（仅本类内部可见）。",
    },
}

UNIT_TITLES = {
    1: "Java开发入门",
    2: "Java编程基础",
    3: "面向对象（上）",
    4: "面向对象（下）",
    5: "异常",
    6: "Java API",
    8: "IO",
    11: "数据库编程",
    12: "图形用户界面",
}


def classify_unit(text: str, default_unit: int = 2) -> int:
    """Heuristically map a question stem/explanation to one of the 9 textbook units."""
    t = text.lower()
    checks = [
        (11, ["jdbc", "mysql", "sql", "select", "insert", "update", "delete", "where", "resultset", "preparedstatement", "drivermanager", "dbutils", "beanhandler", "connection", "druid", "事务", "数据库"]),
        (12, ["swing", "jframe", "jpanel", "jbutton", "jlabel", "jtextfield", "jtextarea", "awt", "gui", "layout", "flowlayout", "borderlayout", "gridlayout", "mouseevent", "mouselistener", "actionlistener", "windowevent", "keyevent", "事件源", "监听器", "对话框", "applet", "文本框", "组件", "窗口", "setsize", "paint("]),
        (8, ["fileinputstream", "fileoutputstream", "filereader", "filewriter", "bufferedreader", "bufferedwriter", "inputstream", "outputstream", "reader", "writer", "java.io", "字节流", "字符流", "文件", "目录", "流对象", "io流", "a.txt", "first.txt", "second.txt", "file类", "exists()"]),
        (5, ["exception", "throwable", "throws", "throw ", "try", "catch", "finally", "error", "异常", "nullpointerexception", "runtimeexception", "arithmeticexception"]),
        (6, ["stringbuffer", "stringbuilder", "string ", "string类", "equals", "substring", "length(", "charat", "localdatetime", "dateformat", "simpledateformat", "random", "math.", "wrapper", "包装类", "integer", "split", "格式化", "常用api", "java.lang", "java.util", "unicode"]),
        (4, ["extends", "super", "implements", "interface", "abstract", "final", "override", "多态", "继承", "接口", "抽象类", "抽象方法", "重写", "向上转型", "向下转型", "内部类", "instanceof", "object"]),
        (3, ["class ", "new ", "this", "static", "private", "protected", "public ", "封装", "构造方法", "构造函数", "重载", "overload", "对象", "成员变量", "成员方法", "类与对象", "类方法", "类变量", "实例变量", "访问控制", "访问修饰", "值传递", "引用传递"]),
        (1, ["jdk", "jre", "jvm", "javac", "java.exe", "javap", "javaw", "字节码", ".class", ".java", "sun", "1995", "跨平台", "虚拟机", "java se", "java ee", "java me", "环境变量", "path", "classpath", "main方法", "执行入口", "bin", "平台无关", "开发工具", "面向过程", "特点"]),
        (2, ["int ", "double", "float", "char ", "boolean", "byte", "short", "long", "数组", "标识符", "关键字", "运算符", "switch", "for(", "for (", "while", "do-while", "break", "continue", "常量", "变量", "数据类型", "类型转换", "表达式", "强制转换", "下标", "回文", "循环", "分支", "3.14", "5/2"]),
    ]
    for unit_id, kws in checks:
        if any(kw in t for kw in kws):
            return unit_id
    return default_unit


def norm_hash(text: str) -> str:
    cleaned = re.sub(r"^\s*\d+[\.．、\s]*", "", text)
    cleaned = re.sub(r"[\s\W_（）()\[\]【】]+", "", cleaned.lower())
    return hashlib.md5(cleaned.encode("utf-8")).hexdigest()[:12]


def read_text_auto(path: Path) -> str:
    raw = path.read_bytes()
    for enc in ("utf-8-sig", "utf-8", "gb18030", "gbk"):
        try:
            return raw.decode(enc)
        except UnicodeDecodeError:
            continue
    return raw.decode("utf-8", errors="replace")


def extract_docx_paragraphs(docx_path: Path, media_prefix: str) -> List[Dict[str, Any]]:
    """Extract ordered paragraphs with text and saved image URLs from a .docx file."""
    MEDIA_DIR.mkdir(parents=True, exist_ok=True)
    out: List[Dict[str, Any]] = []
    with zipfile.ZipFile(docx_path) as z:
        rmap: Dict[str, str] = {}
        rels_name = "word/_rels/document.xml.rels"
        if rels_name in z.namelist():
            rels = ET.fromstring(z.read(rels_name))
            for rel in rels:
                rid = rel.attrib.get("Id")
                target = rel.attrib.get("Target", "")
                if rid and target:
                    rmap[rid] = target

        root = ET.fromstring(z.read("word/document.xml"))
        body = root.find(f"{W_NS}body")
        if body is None:
            return out

        def save_media(target: str) -> Optional[str]:
            zip_member = target.lstrip("/")
            if not zip_member.startswith("word/"):
                zip_member = "word/" + zip_member
            if zip_member not in z.namelist():
                return None
            ext = Path(zip_member).suffix.lower() or ".png"
            base_name = Path(zip_member).stem
            dest_name = f"{media_prefix}_{base_name}{ext}"
            dest = MEDIA_DIR / dest_name
            if not dest.exists():
                dest.write_bytes(z.read(zip_member))
            return f"/media/{dest_name}"

        for para in body.iter(f"{W_NS}p"):
            txt = "".join(t.text or "" for t in para.iter(f"{W_NS}t")).replace("\u00a0", " ").strip()
            images: List[str] = []
            for blip in para.iter(f"{A_NS}blip"):
                rid = blip.attrib.get(f"{R_NS}embed")
                if rid and rid in rmap:
                    url = save_media(rmap[rid])
                    if url:
                        images.append(url)
            for imagedata in para.iter(f"{V_NS}imagedata"):
                rid = imagedata.attrib.get(f"{R_NS}id")
                if rid and rid in rmap:
                    url = save_media(rmap[rid])
                    if url and url not in images:
                        images.append(url)
            if txt or images:
                out.append({"text": txt, "images": images})
    return out


def parse_inline_tf(val: str) -> Optional[bool]:
    v = val.strip()
    if any(k in v for k in ("正确", "√", "对", "True", "TRUE", "T")):
        if any(k in v for k in ("错误", "×", "错", "False", "FALSE", "F")):
            return None
        return True
    if any(k in v for k in ("错误", "×", "错", "False", "FALSE", "F")):
        return False
    return None


def split_inline_options(line: str) -> List[Tuple[str, str]]:
    """Split options like 'A. foo   B. bar   C. baz   D. qux' into [(key, text)]."""
    parts = re.split(r"(?:^|\s{2,}|\t+)(?=[A-D][\.．、\s])", line.strip())
    opts: List[Tuple[str, str]] = []
    for p in parts:
        p = p.strip()
        m = re.match(r"^([A-D])[\.．、]\s*(.*)$", p)
        if m:
            opts.append((m.group(1), m.group(2).strip()))
    if len(opts) >= 2:
        return opts
    # Fallback: single-space separation when A. ... B. ... C. ... D. ...
    matches = list(re.finditer(r"(?:^|\s)([A-D])[\.．、]\s*", line))
    if len(matches) >= 2:
        res = []
        for idx, m in enumerate(matches):
            start = m.end()
            end = matches[idx + 1].start() if idx + 1 < len(matches) else len(line)
            res.append((m.group(1), line[start:end].strip()))
        return res
    return []


def make_short_answer_meta(stem: str, inline_model: str = "") -> Tuple[List[str], str]:
    for key, info in SHORT_ANSWER_CURATED.items():
        if key.lower() in stem.lower():
            return info["keywords"], (inline_model or info["model"])
    # Fallback keyword extraction from model answer
    kws = re.findall(r"[A-Za-z][A-Za-z0-9_]{2,}", inline_model or stem)[:4]
    if not kws:
        kws = ["定义", "特征", "区别", "步骤"]
    return kws, inline_model or "请结合对应章节微课卡片核对核心采分点。"


def parse_paper_1_2_3(num: int) -> Tuple[List[Dict[str, Any]], Dict[str, Any]]:
    path = CORPUS_DIR / f"{num}.docx"
    paras = extract_docx_paragraphs(path, f"p{num}")
    questions: List[Dict[str, Any]] = []
    section = ""
    i = 0
    q_counter = 0

    def next_id() -> str:
        nonlocal q_counter
        q_counter += 1
        return f"p{num}_q{q_counter:02d}"

    while i < len(paras):
        t = paras[i]["text"]
        if re.match(r"^([一二三四五]、)?\s*选择题", t):
            section = "mcq"
            i += 1
            continue
        if re.match(r"^([一二三四五]、)?\s*填空题", t):
            section = "fill"
            i += 1
            continue
        if re.match(r"^([一二三四五]、)?\s*判断题", t):
            section = "tf"
            i += 1
            continue
        if re.match(r"^([一二三四五]、)?\s*简答题", t):
            section = "short_answer"
            i += 1
            continue
        if re.match(r"^([一二三四五]、)?\s*编程题", t):
            section = "coding"
            i += 1
            continue

        if section == "mcq":
            stem_lines = [t]
            options: List[Dict[str, str]] = []
            answer = ""
            i += 1
            while i < len(paras):
                lt = paras[i]["text"]
                if re.match(r"^([一二三四五]、)?\s*(填空题|判断题|简答题|编程题)", lt):
                    break
                if re.match(r"^正确答案\s*[:：]", lt):
                    m = re.search(r"([A-D])", lt)
                    answer = m.group(1) if m else lt.split(":", 1)[-1].strip()
                    i += 1
                    break
                inline_opts = split_inline_options(lt)
                if inline_opts and not options and len(inline_opts) >= 2:
                    for k, v in inline_opts:
                        options.append({"key": k, "text": v})
                elif re.match(r"^[A-D][\.．、]", lt):
                    m = re.match(r"^([A-D])[\.．、]\s*(.*)$", lt)
                    if m:
                        options.append({"key": m.group(1), "text": m.group(2).strip()})
                else:
                    stem_lines.append(lt)
                i += 1
            stem = re.sub(r"^\d+[\.．、]\s*", "", "\n".join(stem_lines).strip())
            if stem and options:
                questions.append({
                    "id": next_id(),
                    "source": f"{num}.docx",
                    "paperId": f"paper-{num}",
                    "type": "mcq",
                    "unitId": classify_unit(stem),
                    "stem": stem,
                    "options": options,
                    "answer": answer,
                    "acceptedAnswers": [answer] if answer else [],
                    "images": [],
                    "explanation": f"正确答案：{answer}。请结合选项逐项排查核心概念或语法边界。",
                    "variantGroupId": norm_hash(stem),
                    "isExtension": False,
                })
        elif section == "fill":
            stem_lines = [t]
            answer = ""
            i += 1
            while i < len(paras):
                lt = paras[i]["text"]
                if re.match(r"^([一二三四五]、)?\s*(选择题|判断题|简答题|编程题)", lt):
                    break
                if re.match(r"^正确答案\s*[:：]", lt):
                    answer = re.split(r"[:：]", lt, maxsplit=1)[1].strip()
                    i += 1
                    break
                stem_lines.append(lt)
                i += 1
            stem = re.sub(r"^\d+[\.．、]\s*", "", "\n".join(stem_lines).strip())
            if stem and answer:
                # Normalize full-width ！= -> !=
                norm_ans = answer.replace("！", "!").replace("；", ";").replace("（", "(").replace("）", ")")
                accepted = list({answer.strip(), norm_ans.strip()})
                questions.append({
                    "id": next_id(),
                    "source": f"{num}.docx",
                    "paperId": f"paper-{num}",
                    "type": "fill",
                    "unitId": classify_unit(stem + " " + norm_ans),
                    "stem": stem,
                    "options": [],
                    "answer": norm_ans.strip(),
                    "acceptedAnswers": accepted,
                    "images": [],
                    "explanation": f"标准答案：{norm_ans.strip()}。",
                    "variantGroupId": norm_hash(stem),
                    "isExtension": False,
                })
        elif section == "tf":
            stem = re.sub(r"^\d+[\.．、]\s*", "", t)
            ans_bool: Optional[bool] = None
            i += 1
            if i < len(paras) and re.match(r"^正确答案\s*[:：]", paras[i]["text"]):
                ans_bool = parse_inline_tf(re.split(r"[:：]", paras[i]["text"], maxsplit=1)[1])
                i += 1
            if stem and ans_bool is not None:
                questions.append({
                    "id": next_id(),
                    "source": f"{num}.docx",
                    "paperId": f"paper-{num}",
                    "type": "tf",
                    "unitId": classify_unit(stem),
                    "stem": stem,
                    "options": [{"key": "T", "text": "正确 (√)"}, {"key": "F", "text": "错误 (×)"}],
                    "answer": ans_bool,
                    "acceptedAnswers": ["true" if ans_bool else "false"],
                    "images": [],
                    "explanation": f"本题表述{'正确' if ans_bool else '错误'}，重点关注题干中的关键字与语法规则边界。",
                    "variantGroupId": norm_hash(stem),
                    "isExtension": False,
                })
        elif section == "short_answer":
            stem = re.sub(r"^\d+[\.．、]\s*", "", t)
            model_lines = []
            i += 1
            while i < len(paras):
                lt = paras[i]["text"]
                if re.match(r"^([一二三四五]、)?\s*(编程题|读程序|判断题|选择题|填空题)", lt) or re.match(r"^\d+[\.．、]", lt):
                    break
                model_lines.append(lt)
                i += 1
            kws, model = make_short_answer_meta(stem, "\n".join(model_lines).strip())
            questions.append({
                "id": next_id(),
                "source": f"{num}.docx",
                "paperId": f"paper-{num}",
                "type": "short_answer",
                "unitId": classify_unit(stem + " " + model),
                "stem": stem,
                "options": [],
                "answer": model,
                "keywords": kws,
                "acceptedAnswers": [],
                "images": [],
                "explanation": model,
                "variantGroupId": norm_hash(stem),
                "isExtension": False,
            })
        elif section == "coding":
            stem_lines = [t]
            i += 1
            while i < len(paras):
                lt = paras[i]["text"]
                if re.match(r"^\d+[\.．、]\s*(?!\()", lt) and not lt.startswith("（"):
                    break
                stem_lines.append(lt)
                i += 1
            stem = re.sub(r"^\d+[\.．、]\s*", "", "\n".join(stem_lines).strip())
            if len(stem) > 8:
                questions.append({
                    "id": next_id(),
                    "source": f"{num}.docx",
                    "paperId": f"paper-{num}",
                    "type": "coding",
                    "unitId": classify_unit(stem),
                    "stem": stem,
                    "options": [],
                    "answer": "见代码锻造坊参考实现",
                    "acceptedAnswers": [],
                    "images": [],
                    "explanation": "可点击前往「代码锻造坊」使用三阶脚手架与真实 JDK 27 编译运行验证。",
                    "variantGroupId": norm_hash(stem[:60]),
                    "isExtension": False,
                })
        else:
            i += 1

    paper = {
        "id": f"paper-{num}",
        "title": f"模拟真题卷 {num}（{num}.docx）",
        "kind": "exam",
        "source": f"{num}.docx",
        "durationMinutes": 90,
        "questionIds": [q["id"] for q in questions],
        "hasImages": False,
    }
    return questions, paper


def parse_paper_4_to_9(num: int) -> Tuple[List[Dict[str, Any]], Dict[str, Any]]:
    path = CORPUS_DIR / f"{num}.docx"
    paras = extract_docx_paragraphs(path, f"p{num}")
    questions: List[Dict[str, Any]] = []
    section = ""
    i = 0
    q_counter = 0

    def next_id() -> str:
        nonlocal q_counter
        q_counter += 1
        return f"p{num}_q{q_counter:02d}"

    def extract_inline_paren_ans(text: str, pattern: str = r"[（(]\s*([A-D])\s*[）)]") -> Tuple[str, str]:
        m = re.search(pattern, text)
        if m:
            ans = m.group(1)
            cleaned = text[: m.start()] + "（  ）" + text[m.end() :]
            return cleaned, ans
        return text, ""

    while i < len(paras):
        t = paras[i]["text"]
        imgs = paras[i]["images"]

        if re.match(r"^选择题\s*[（(]", t):
            section = "mcq"
            i += 1
            continue
        if re.match(r"^判断题\s*[（(]", t):
            section = "tf"
            i += 1
            continue
        if re.match(r"^填空题\s*[（(]", t):
            section = "mixed_img"
            i += 1
            continue
        if re.match(r"^(主观题|编程题)\s*[（(]", t):
            section = "coding"
            i += 1
            continue

        if section == "mcq":
            if not t:
                i += 1
                continue
            stem_raw = re.sub(r"^\d+[\.．、]\s*", "", t)
            stem_clean, ans = extract_inline_paren_ans(stem_raw)
            q_imgs = list(imgs)
            options: List[Dict[str, str]] = []
            extra_lines = []
            i += 1
            while i < len(paras):
                lt = paras[i]["text"]
                limgs = paras[i]["images"]
                if re.match(r"^(选择题|判断题|填空题|主观题|编程题)\s*[（(]", lt):
                    break
                if re.match(r"^\d+[\.．、]\s*", lt) and (options or limgs):
                    break
                if limgs:
                    q_imgs.extend(limgs)
                if lt:
                    inline_opts = split_inline_options(lt)
                    if len(inline_opts) >= 2:
                        for k, v in inline_opts:
                            options.append({"key": k, "text": v})
                    elif re.match(r"^[A-D][\.．、]", lt):
                        m = re.match(r"^([A-D])[\.．、]\s*(.*)$", lt)
                        if m:
                            options.append({"key": m.group(1), "text": m.group(2).strip()})
                    elif not options:
                        if not ans:
                            lt2, a2 = extract_inline_paren_ans(lt)
                            if a2:
                                ans = a2
                                lt = lt2
                        extra_lines.append(lt)
                    else:
                        options[-1]["text"] += " " + lt
                i += 1
            full_stem = stem_clean + ("\n" + "\n".join(extra_lines) if extra_lines else "")
            if full_stem.strip() and options:
                questions.append({
                    "id": next_id(),
                    "source": f"{num}.docx",
                    "paperId": f"paper-{num}",
                    "type": "mcq",
                    "unitId": classify_unit(full_stem + " " + " ".join(o["text"] for o in options)),
                    "stem": full_stem.strip(),
                    "options": options,
                    "answer": ans,
                    "acceptedAnswers": [ans] if ans else [],
                    "images": q_imgs,
                    "explanation": f"正确答案：{ans}。" + ("可点击放大原卷代码截图核对细节。" if q_imgs else "请仔细辨析核心语法规则。"),
                    "variantGroupId": norm_hash(full_stem + ("_img" if q_imgs else "")),
                    "isExtension": False,
                })

        elif section == "tf":
            if not t:
                i += 1
                continue
            stem_raw = re.sub(r"^\d+[\.．、]\s*", "", t)
            m = re.search(r"[（(]\s*(√|×|对|错|正确|错误)\s*[）)]\s*$", stem_raw)
            if m:
                ans_bool = parse_inline_tf(m.group(1))
                stem = stem_raw[: m.start()].strip()
                questions.append({
                    "id": next_id(),
                    "source": f"{num}.docx",
                    "paperId": f"paper-{num}",
                    "type": "tf",
                    "unitId": classify_unit(stem),
                    "stem": stem,
                    "options": [{"key": "T", "text": "正确 (√)"}, {"key": "F", "text": "错误 (×)"}],
                    "answer": ans_bool,
                    "acceptedAnswers": ["true" if ans_bool else "false"],
                    "images": imgs,
                    "explanation": f"本题表述{'正确 (√)' if ans_bool else '错误 (×)'}。",
                    "variantGroupId": norm_hash(stem),
                    "isExtension": False,
                })
            i += 1

        elif section == "mixed_img":
            if "挑错题" in t:
                stem_raw = re.sub(r"^\d+[\.．、]\s*", "", t)
                stem_clean, ans = extract_inline_paren_ans(stem_raw)
                stem_clean = re.sub(r"[。．]?\s*$", "", stem_clean).strip()
                q_imgs = list(imgs)
                i += 1
                while i < len(paras):
                    lt = paras[i]["text"]
                    limgs = paras[i]["images"]
                    if re.match(r"^(选择题|判断题|填空题|主观题|编程题)\s*[（(]", lt) or "挑错题" in lt or "读程序题" in lt:
                        break
                    if limgs:
                        q_imgs.extend(limgs)
                    if lt and not ans:
                        m = re.search(r"[（(]\s*([A-D])\s*[）)]", lt)
                        if m:
                            ans = m.group(1)
                    i += 1
                questions.append({
                    "id": next_id(),
                    "source": f"{num}.docx",
                    "paperId": f"paper-{num}",
                    "type": "bug_hunt",
                    "unitId": classify_unit(stem_clean, default_unit=4),
                    "stem": stem_clean.replace("（  ）", "").strip(" 。"),
                    "options": [
                        {"key": "A", "text": "【代码A】行有误"},
                        {"key": "B", "text": "【代码B】行有误"},
                        {"key": "C", "text": "【代码C】行有误"},
                        {"key": "D", "text": "【代码D】行有误"},
                    ],
                    "answer": ans,
                    "acceptedAnswers": [ans] if ans else [],
                    "images": q_imgs,
                    "explanation": f"正确答案为 [{ans}]。请放大原卷代码截图，重点排查访问权限、static/final、构造方法、数组下标与空指针陷阱。",
                    "variantGroupId": f"img_{num}_{q_counter}",
                    "isExtension": False,
                })
            elif "读程序题" in t:
                stem_raw = re.sub(r"^\d+[\.．、]\s*", "", t)
                ans = ""
                # Check if answer is inline at end of prompt: （5） or （5:15） or （9876）
                m_end = re.search(r"[（(]([^（）()]+)[）)]\s*$", stem_raw)
                stem_clean = stem_raw
                if m_end and m_end.group(1).strip():
                    ans = m_end.group(1).strip()
                    stem_clean = stem_raw[: m_end.start()].strip()
                q_imgs = list(imgs)
                i += 1
                while i < len(paras):
                    lt = paras[i]["text"]
                    limgs = paras[i]["images"]
                    if re.match(r"^(选择题|判断题|填空题|主观题|编程题)\s*[（(]", lt) or "挑错题" in lt or "读程序题" in lt:
                        break
                    if limgs:
                        q_imgs.extend(limgs)
                    if lt and not ans:
                        m = re.match(r"^[（(]\s*(.+?)\s*[）)]$", lt)
                        if m:
                            ans = m.group(1).strip()
                        elif len(lt) <= 40:
                            ans = lt.strip()
                    i += 1
                norm_ans = ans.replace("：", ":").replace("，", ",").strip()
                accepted = list({ans.strip(), norm_ans, norm_ans.replace(" ", "")}) if ans else []
                questions.append({
                    "id": next_id(),
                    "source": f"{num}.docx",
                    "paperId": f"paper-{num}",
                    "type": "code_trace",
                    "unitId": classify_unit(stem_clean, default_unit=4),
                    "stem": stem_clean,
                    "options": [],
                    "answer": norm_ans,
                    "acceptedAnswers": accepted,
                    "images": q_imgs,
                    "explanation": f"正确运行输出为：{norm_ans}。建议在草稿纸上逐步记录变量值与方法调用栈。",
                    "variantGroupId": f"trace_{num}_{q_counter}",
                    "isExtension": False,
                })
            else:
                i += 1

        elif section == "coding":
            if not t and not imgs:
                i += 1
                continue
            stem_lines = [t] if t else []
            q_imgs = list(imgs)
            i += 1
            while i < len(paras):
                lt = paras[i]["text"]
                limgs = paras[i]["images"]
                if re.match(r"^(\d+[\.．、]\s*)?编程题", lt):
                    break
                if lt:
                    stem_lines.append(lt)
                if limgs:
                    q_imgs.extend(limgs)
                i += 1
            stem = re.sub(r"^\d+[\.．、]\s*", "", "\n".join(stem_lines).strip())
            if stem:
                questions.append({
                    "id": next_id(),
                    "source": f"{num}.docx",
                    "paperId": f"paper-{num}",
                    "type": "coding",
                    "unitId": classify_unit(stem),
                    "stem": stem,
                    "options": [],
                    "answer": "见代码锻造坊参考实现",
                    "acceptedAnswers": [],
                    "images": q_imgs,
                    "explanation": "可点击前往「代码锻造坊」使用三阶脚手架与真实 JDK 27 编译运行验证。",
                    "variantGroupId": norm_hash(stem[:60]),
                    "isExtension": False,
                })
        else:
            i += 1

    paper = {
        "id": f"paper-{num}",
        "title": f"机考代码专项卷 {num}（{num}.docx）",
        "kind": "exam",
        "source": f"{num}.docx",
        "durationMinutes": 90,
        "questionIds": [q["id"] for q in questions],
        "hasImages": any(bool(q["images"]) for q in questions),
    }
    return questions, paper


def parse_paper_10() -> Tuple[List[Dict[str, Any]], Dict[str, Any]]:
    path = CORPUS_DIR / "10.docx"
    paras = extract_docx_paragraphs(path, "p10")
    questions: List[Dict[str, Any]] = []
    section = ""
    i = 0
    q_counter = 0

    def next_id() -> str:
        nonlocal q_counter
        q_counter += 1
        return f"p10_q{q_counter:02d}"

    while i < len(paras):
        t = paras[i]["text"]
        if t.startswith("一、填空题"):
            section = "fill"; i += 1; continue
        if t.startswith("二、单选题"):
            section = "mcq"; i += 1; continue
        if t.startswith("三、判断题"):
            section = "tf"; i += 1; continue
        if t.startswith("四、读程序"):
            section = "code_trace"; i += 1; continue
        if t.startswith("五、编程题"):
            section = "coding"; i += 1; continue

        if section == "fill":
            stem = t
            i += 1
            ans_raw = ""
            if i < len(paras) and paras[i]["text"].startswith("答案"):
                ans_raw = re.split(r"[:：]", paras[i]["text"], maxsplit=1)[1].strip()
                i += 1
            if stem and ans_raw:
                # Extract clean primary answer (e.g. "FileReader 或 BufferedReader（...）")
                clean_head = re.split(r"[（(]", ans_raw)[0].strip()
                alts = [a.strip() for a in re.split(r"或|/", clean_head) if a.strip()]
                questions.append({
                    "id": next_id(),
                    "source": "10.docx",
                    "paperId": "paper-10",
                    "type": "fill",
                    "unitId": classify_unit(stem + " " + clean_head),
                    "stem": stem,
                    "options": [],
                    "answer": alts[0],
                    "acceptedAnswers": alts,
                    "images": [],
                    "explanation": f"标准答案：{ans_raw}",
                    "variantGroupId": norm_hash(stem),
                    "isExtension": False,
                })
        elif section == "mcq":
            stem = t
            options = []
            ans = ""
            i += 1
            while i < len(paras):
                lt = paras[i]["text"]
                if lt.startswith("三、判断题"):
                    break
                if lt.startswith("答案"):
                    m = re.search(r"([A-D])", lt)
                    ans = m.group(1) if m else ""
                    i += 1
                    break
                m = re.match(r"^([A-D])[\.．、]\s*(.*)$", lt)
                if m:
                    options.append({"key": m.group(1), "text": m.group(2).strip()})
                else:
                    stem += "\n" + lt
                i += 1
            if stem and options:
                questions.append({
                    "id": next_id(),
                    "source": "10.docx",
                    "paperId": "paper-10",
                    "type": "mcq",
                    "unitId": classify_unit(stem),
                    "stem": stem.strip(),
                    "options": options,
                    "answer": ans,
                    "acceptedAnswers": [ans] if ans else [],
                    "images": [],
                    "explanation": f"正确答案：{ans}。",
                    "variantGroupId": norm_hash(stem),
                    "isExtension": False,
                })
        elif section == "tf":
            stem = re.sub(r"[（(]\s*[）)]\s*$", "", t).strip()
            i += 1
            ans_bool = None
            if i < len(paras) and paras[i]["text"].startswith("答案"):
                ans_bool = parse_inline_tf(re.split(r"[:：]", paras[i]["text"], maxsplit=1)[1])
                i += 1
            if stem and ans_bool is not None:
                questions.append({
                    "id": next_id(),
                    "source": "10.docx",
                    "paperId": "paper-10",
                    "type": "tf",
                    "unitId": classify_unit(stem),
                    "stem": stem,
                    "options": [{"key": "T", "text": "正确 (√)"}, {"key": "F", "text": "错误 (×)"}],
                    "answer": ans_bool,
                    "acceptedAnswers": ["true" if ans_bool else "false"],
                    "images": [],
                    "explanation": f"本题表述{'正确' if ans_bool else '错误'}。",
                    "variantGroupId": norm_hash(stem),
                    "isExtension": False,
                })
        elif section == "code_trace":
            code_lines = []
            ans = ""
            i += 1 if t.lower().startswith("java复制代码") else 0
            while i < len(paras):
                lt = paras[i]["text"]
                if lt.startswith("五、编程题") or (lt.lower().startswith("java复制代码") and code_lines):
                    break
                if lt.startswith("答案") or lt.startswith("输出结果"):
                    ans = re.split(r"[:：]", lt, maxsplit=1)[1].strip()
                    i += 1
                    break
                if not lt.lower().startswith("java复制代码"):
                    code_lines.append(lt)
                i += 1
            if code_lines and ans:
                questions.append({
                    "id": next_id(),
                    "source": "10.docx",
                    "paperId": "paper-10",
                    "type": "code_trace",
                    "unitId": classify_unit("\n".join(code_lines)),
                    "stem": "阅读下列 Java 程序，写出运行输出结果：\n" + "\n".join(code_lines),
                    "codeSnippet": "\n".join(code_lines),
                    "options": [],
                    "answer": ans,
                    "acceptedAnswers": [ans, ans.replace(" ", ""), ans.replace("：", ":")],
                    "images": [],
                    "explanation": f"程序运行输出为：{ans}。",
                    "variantGroupId": norm_hash("\n".join(code_lines)),
                    "isExtension": False,
                })
        elif section == "coding":
            stem = t
            code_lines = []
            i += 1
            while i < len(paras):
                lt = paras[i]["text"]
                if not lt.lower().startswith("java复制代码"):
                    code_lines.append(lt)
                i += 1
            if stem:
                ref_code = "\n".join(code_lines)
                if "public class Main" in ref_code and ref_code.count("{") > ref_code.count("}"):
                    ref_code += "\n        double[] sc = {85, 90, 95};\n        UniversityStudent u = new UniversityStudent(\"张三\", 20, sc, \"计算机\");\n        System.out.println(u);\n    }\n}"
                questions.append({
                    "id": next_id(),
                    "source": "10.docx",
                    "paperId": "paper-10",
                    "type": "coding",
                    "unitId": classify_unit(stem),
                    "stem": stem,
                    "referenceCode": ref_code,
                    "options": [],
                    "answer": "见代码锻造坊参考实现",
                    "acceptedAnswers": [],
                    "images": [],
                    "explanation": "使用继承创建 UniversityStudent 并计算三门课平均分。",
                    "variantGroupId": norm_hash(stem[:60]),
                    "isExtension": False,
                })
        else:
            i += 1

    paper = {
        "id": "paper-10",
        "title": "综合复习卷 10（10.docx）",
        "kind": "exam",
        "source": "10.docx",
        "durationMinutes": 90,
        "questionIds": [q["id"] for q in questions],
        "hasImages": False,
    }
    return questions, paper


def parse_doc_paper(num: int, answer_map: Dict[str, Any]) -> Tuple[List[Dict[str, Any]], Dict[str, Any]]:
    text = extract_doc_text(CORPUS_DIR / f"{num}.doc")
    cleaned_lines = []
    for raw_l in text.splitlines():
        l = re.sub(r"[\x00-\x08\x0e-\x1f]", "", raw_l).replace("\u00a0", " ").replace("\t", "  ").strip()
        if not l or len(l) < 2:
            continue
        # Split merged TF questions like '....（   ）4．Applet...'
        parts = re.split(r"(?=[（(]\s*[）)]\s*\d+[\.．、])", l)
        for p in parts:
            p = p.strip()
            if p:
                cleaned_lines.append(p)
    lines = cleaned_lines
    questions: List[Dict[str, Any]] = []
    section = ""
    counts = {"mcq": 0, "fill": 0, "tf": 0, "short_answer": 0}
    q_counter = 0

    def next_id() -> str:
        nonlocal q_counter
        q_counter += 1
        return f"p{num}_q{q_counter:02d}"

    i = 0
    while i < len(lines):
        l = lines[i]
        if re.match(r"^一、\s*单项选择题", l):
            section = "mcq"; i += 1; continue
        if re.match(r"^二、\s*填空题", l):
            section = "fill"; i += 1; continue
        if re.match(r"^三、\s*判断题", l):
            section = "tf"; i += 1; continue
        if re.match(r"^四、[\.．\s]*简答题", l):
            section = "short_answer"; i += 1; continue

        if section == "mcq":
            stem = re.sub(r"^\d+[\.．、\s]+", "", l)
            opts: List[Dict[str, str]] = []
            i += 1
            while i < len(lines) and re.match(r"^[A-D][\.．、\s]", lines[i]):
                for k, v in split_inline_options(lines[i]):
                    opts.append({"key": k, "text": v})
                i += 1
            idx = counts["mcq"]
            counts["mcq"] += 1
            ans, exp = answer_map["mcq"][idx]
            questions.append({
                "id": next_id(),
                "source": f"{num}.doc",
                "paperId": f"paper-{num}",
                "type": "mcq",
                "unitId": classify_unit(stem),
                "stem": stem,
                "options": opts,
                "answer": ans,
                "acceptedAnswers": [ans],
                "images": [],
                "explanation": exp,
                "variantGroupId": norm_hash(stem),
                "isExtension": False,
            })
        elif section == "fill":
            stem = re.sub(r"^\d+[\.．、\s]+", "", l)
            idx = counts["fill"]
            counts["fill"] += 1
            accepted, exp = answer_map["fill"][idx]
            questions.append({
                "id": next_id(),
                "source": f"{num}.doc",
                "paperId": f"paper-{num}",
                "type": "fill",
                "unitId": classify_unit(stem + " " + accepted[0]),
                "stem": re.sub(r"\s{3,}", " ______ ", stem).strip(),
                "options": [],
                "answer": accepted[0],
                "acceptedAnswers": accepted,
                "images": [],
                "explanation": exp,
                "variantGroupId": norm_hash(stem),
                "isExtension": False,
            })
            i += 1
        elif section == "tf":
            stem = re.sub(r"^[（(]\s*[）)]\s*\d+[\.．、\s]*", "", l).strip()
            idx = counts["tf"]
            counts["tf"] += 1
            ans_bool, exp = answer_map["tf"][idx]
            questions.append({
                "id": next_id(),
                "source": f"{num}.doc",
                "paperId": f"paper-{num}",
                "type": "tf",
                "unitId": classify_unit(stem),
                "stem": stem,
                "options": [{"key": "T", "text": "正确 (√)"}, {"key": "F", "text": "错误 (×)"}],
                "answer": ans_bool,
                "acceptedAnswers": ["true" if ans_bool else "false"],
                "images": [],
                "explanation": exp,
                "variantGroupId": norm_hash(stem),
                "isExtension": False,
            })
            i += 1
        elif section == "short_answer":
            stem = re.sub(r"^\d+[\.．、\s]+", "", l).strip()
            idx = counts["short_answer"]
            counts["short_answer"] += 1
            sa = answer_map["short_answer"][idx]
            questions.append({
                "id": next_id(),
                "source": f"{num}.doc",
                "paperId": f"paper-{num}",
                "type": "short_answer",
                "unitId": classify_unit(stem + " " + sa["model"]),
                "stem": stem,
                "options": [],
                "answer": sa["model"],
                "keywords": sa["keywords"],
                "acceptedAnswers": [],
                "images": [],
                "explanation": sa["model"],
                "variantGroupId": norm_hash(stem),
                "isExtension": False,
            })
            i += 1
        else:
            i += 1

    paper = {
        "id": f"paper-{num}",
        "title": f"传统综合卷 {num}（{num}.doc）",
        "kind": "exam",
        "source": f"{num}.doc",
        "durationMinutes": 90,
        "questionIds": [q["id"] for q in questions],
        "hasImages": False,
    }
    return questions, paper


def parse_unit_test_answers() -> Dict[int, Dict[str, List[Any]]]:
    text = extract_doc_text(CORPUS_DIR / "单元测试" / "《Java程序设计任务驱动教程》_单元测试答案.doc")
    lines = [l.replace("\u00a0", " ").strip() for l in text.splitlines() if l.strip()]
    header_map = {
        "Java开发入门": 1,
        "Java编程基础": 2,
        "面向对象（上）": 3,
        "面向对象（下）": 4,
        "异常": 5,
        "Java API": 6,
        "单元8 IO": 8,
        "单元11 数据库编程": 11,
        "单元12 图形用户界面": 12,
    }
    res: Dict[int, Dict[str, List[Any]]] = {}
    cur_unit: Optional[int] = None
    cur_sec = ""
    for l in lines:
        if l in header_map:
            cur_unit = header_map[l]
            res[cur_unit] = {"fill": [], "tf": [], "mcq": []}
            cur_sec = ""
            continue
        if cur_unit is None:
            continue
        if l.startswith("一、填空"):
            cur_sec = "fill"; continue
        if l.startswith("二、判断"):
            cur_sec = "tf"; continue
        if l.startswith("三、选择"):
            cur_sec = "mcq"; continue

        if cur_sec == "fill":
            val = re.sub(r"^\d+[\.．、]\s*", "", l).strip()
            if val != "":
                res[cur_unit]["fill"].append(val)
        elif cur_sec == "tf":
            toks = re.findall(r"(对|错|√|×)", l)
            for tk in toks:
                res[cur_unit]["tf"].append(tk in ("对", "√"))
        elif cur_sec == "mcq":
            # Handle '1. D  2. B  3.、D  B  2. A'
            toks = re.findall(r"(?<![A-Za-z])([A-D])(?![A-Za-z])", l)
            res[cur_unit]["mcq"].extend(toks)
    return res


def parse_unit_tests() -> Tuple[List[Dict[str, Any]], List[Dict[str, Any]]]:
    ans_by_unit = parse_unit_test_answers()
    questions: List[Dict[str, Any]] = []
    papers: List[Dict[str, Any]] = []

    pdfs = sorted(glob.glob(str(CORPUS_DIR / "单元测试" / "*.pdf")))
    for pdf_path in pdfs:
        fname = os.path.basename(pdf_path)
        m = re.search(r"单元(\d+)", fname)
        if not m:
            continue
        unit_id = int(m.group(1))
        doc = pymupdf.open(pdf_path)
        full_text = "\n".join(pg.get_text("text") for pg in doc).replace("\u00a0", " ")
        lines = [l.strip() for l in full_text.splitlines() if l.strip()]

        sec = ""
        buckets: Dict[str, List[str]] = {"fill": [], "tf": [], "mcq": []}
        cur_buf: List[str] = []

        def flush():
            if cur_buf and sec in buckets:
                buckets[sec].append("\n".join(cur_buf).strip())
                cur_buf.clear()

        for l in lines:
            if re.match(r"^单元\s*\d+", l) or re.match(r"^单元测试", l):
                continue
            if re.match(r"^一、填空", l):
                flush(); sec = "fill"; continue
            if re.match(r"^二、判断", l):
                flush(); sec = "tf"; continue
            if re.match(r"^三、选择", l):
                flush(); sec = "mcq"; continue
            if re.match(r"^\d+[\.．、]", l) and sec:
                flush()
                cur_buf.append(l)
            elif sec:
                cur_buf.append(l)
        flush()

        unit_ans = ans_by_unit[unit_id]
        paper_qids: List[str] = []

        # 5 Fill
        for idx, raw in enumerate(buckets["fill"]):
            stem = re.sub(r"^\d+[\.．、\s]*", "", raw).strip()
            ans = unit_ans["fill"][idx]
            alts = [a.strip() for a in re.split(r"[、,/，]", ans) if a.strip()]
            accepted = list({ans, *alts})
            qid = f"ut{unit_id}_fill_{idx + 1}"
            questions.append({
                "id": qid,
                "source": f"单元测试-单元{unit_id}",
                "paperId": f"unit-test-{unit_id}",
                "type": "fill",
                "unitId": unit_id,
                "stem": stem,
                "options": [],
                "answer": ans,
                "acceptedAnswers": accepted,
                "images": [],
                "explanation": f"参考答案：{ans}（来自《Java程序设计任务驱动教程》单元测试答案）。",
                "variantGroupId": norm_hash(stem),
                "isExtension": False,
            })
            paper_qids.append(qid)

        # 5 TF
        for idx, raw in enumerate(buckets["tf"]):
            stem = re.sub(r"^\d+[\.．、\s]*", "", raw)
            stem = re.sub(r"[（(]\s*[）)]\s*$", "", stem).strip()
            ans_bool = unit_ans["tf"][idx]
            qid = f"ut{unit_id}_tf_{idx + 1}"
            questions.append({
                "id": qid,
                "source": f"单元测试-单元{unit_id}",
                "paperId": f"unit-test-{unit_id}",
                "type": "tf",
                "unitId": unit_id,
                "stem": stem,
                "options": [{"key": "T", "text": "正确 (√)"}, {"key": "F", "text": "错误 (×)"}],
                "answer": ans_bool,
                "acceptedAnswers": ["true" if ans_bool else "false"],
                "images": [],
                "explanation": f"本题答案：{'正确 (√)' if ans_bool else '错误 (×)'}。",
                "variantGroupId": norm_hash(stem),
                "isExtension": False,
            })
            paper_qids.append(qid)

        # 5 MCQ
        for idx, raw in enumerate(buckets["mcq"]):
            raw_clean = re.sub(r"^\d+[\.．、\s]*", "", raw).strip()
            raw_lines = raw_clean.splitlines()
            stem_parts: List[str] = []
            opts: List[Dict[str, str]] = []
            for rl in raw_lines:
                inline = split_inline_options(rl)
                if len(inline) >= 2:
                    for k, v in inline:
                        opts.append({"key": k, "text": v})
                elif re.match(r"^[A-D][\.．、\s]", rl):
                    mopt = re.match(r"^([A-D])[\.．、]\s*(.*)$", rl)
                    if mopt:
                        opts.append({"key": mopt.group(1), "text": mopt.group(2).strip()})
                elif not opts:
                    stem_parts.append(rl)
                else:
                    opts[-1]["text"] += " " + rl
            stem = "\n".join(stem_parts).strip()
            ans = unit_ans["mcq"][idx]
            qid = f"ut{unit_id}_mcq_{idx + 1}"
            questions.append({
                "id": qid,
                "source": f"单元测试-单元{unit_id}",
                "paperId": f"unit-test-{unit_id}",
                "type": "mcq",
                "unitId": unit_id,
                "stem": stem,
                "options": opts,
                "answer": ans,
                "acceptedAnswers": [ans],
                "images": [],
                "explanation": f"正确答案：{ans}（来自《Java程序设计任务驱动教程》单元测试答案）。",
                "variantGroupId": norm_hash(stem),
                "isExtension": False,
            })
            paper_qids.append(qid)

        papers.append({
            "id": f"unit-test-{unit_id}",
            "title": f"单元测试 {unit_id}：{UNIT_TITLES[unit_id]}",
            "kind": "unit_test",
            "unitId": unit_id,
            "source": fname,
            "durationMinutes": 20,
            "questionIds": paper_qids,
            "hasImages": False,
        })

    papers.sort(key=lambda p: p["unitId"])
    return questions, papers


def generate_parsons_from_code(code: str, max_blocks: int = 10) -> Dict[str, Any]:
    """Generate Lv.1 Faded Parsons puzzle blocks from Java reference source."""
    raw_lines = [l.rstrip() for l in code.splitlines()]
    meaningful = [l for l in raw_lines if l.strip() and not l.strip().startswith("//") and not l.strip().startswith("/*") and not l.strip().startswith("*")]
    # Skip package declarations for standalone sandbox compatibility
    meaningful = [l for l in meaningful if not l.strip().startswith("package ")]
    if len(meaningful) > max_blocks:
        # Group contiguous lines evenly into ~max_blocks logical chunks
        step = max(1, (len(meaningful) + max_blocks - 1) // max_blocks)
        chunks = ["\n".join(meaningful[j : j + step]) for j in range(0, len(meaningful), step)]
    else:
        chunks = meaningful[:]

    blocks = []
    blanks_added = 0
    for idx, ch in enumerate(chunks):
        indent = len(ch) - len(ch.lstrip(" "))
        display = ch
        blank_answer = None
        if blanks_added < 2 and any(kw in ch for kw in ("println(", "new ", "return ", "for (", "if (")):
            m = re.search(r'"([^"]{1,20})"', ch)
            if m:
                blank_answer = m.group(1)
                display = ch.replace(f'"{blank_answer}"', '"____"', 1)
                blanks_added += 1
            elif "return " in ch:
                m2 = re.search(r"return\s+([^;]{1,18});", ch)
                if m2:
                    blank_answer = m2.group(1).strip()
                    display = ch.replace(f"return {m2.group(1)};", "return ____;", 1)
                    blanks_added += 1
        blocks.append({
            "id": f"b{idx + 1}",
            "code": ch,
            "display": display,
            "indent": indent // 4,
            "blankAnswer": blank_answer,
            "distractor": False,
        })

    # Add 1-2 realistic beginner distractor blocks
    distractors = [
        {"id": "d1", "code": "public static int main(String args)", "display": "public static int main(String args)", "indent": 1, "blankAnswer": None, "distractor": True, "reason": "main 方法返回值必须是 void，且参数为 String[] args"},
        {"id": "d2", "code": 'System.out.print("错误类型")', "display": 'System.out.print("错误类型")', "indent": 2, "blankAnswer": None, "distractor": True, "reason": "语句末尾缺少英文分号 ;"},
    ]
    return {"blocks": blocks, "distractors": distractors[:2 if len(blocks) >= 4 else 1]}


def make_skeleton(code: str) -> str:
    """Keep class/method signatures and strip inner method body lines to TODO comments."""
    out = []
    depth = 0
    todo_emitted = False
    for line in code.splitlines():
        if line.strip().startswith("package "):
            continue
        opens = line.count("{")
        closes = line.count("}")
        if depth <= 1 or "public static void main" in line or re.match(r"^\s*(public|private|protected)?\s*(class|interface|abstract)\b", line):
            out.append(line)
            if depth >= 2 and opens == 0 and closes == 0:
                pass
            todo_emitted = False
        elif depth >= 2 and closes > 0 and depth - closes <= 1:
            out.append(line)
            todo_emitted = False
        elif not todo_emitted:
            out.append("        // TODO: 在此处补充核心实现逻辑")
            todo_emitted = True
        depth += opens - closes
    return "\n".join(out)


def strip_package(code: str) -> str:
    return "\n".join(l for l in code.splitlines() if not l.strip().startswith("package ")).strip()


def build_labs(exam_coding_questions: List[Dict[str, Any]]) -> List[Dict[str, Any]]:
    labs: List[Dict[str, Any]] = []
    ans_root = CORPUS_DIR / "单元实训" / "单元实训参考答案"

    def load_java(rel: str) -> str:
        p = ans_root / rel
        if p.exists():
            return strip_package(read_text_auto(p))
        return ""

    # Curated, runnable specifications for all 9 unit practical lab groups
    lab_specs = [
        {
            "id": "lab-1-1",
            "unitId": 1,
            "title": "实训 1.1：欢迎进入 Java 世界",
            "mode": "console_oop",
            "prompt": "编写一个 Java 程序，在控制台输出“欢迎进入Java 世界！”（注意中英文符号与空格）。",
            "mainClass": "Test01",
            "refFiles": ["chapter01/src/Test01.java"],
            "stdin": "",
            "expectedContains": ["欢迎进入Java"],
            "xp": 60,
        },
        {
            "id": "lab-2-1",
            "unitId": 2,
            "title": "实训 2.1：回文数判断",
            "mode": "console_oop",
            "prompt": "获取用户输入一个 4 位整数，判断它是否是回文数（正读反读相等，如 1221 是回文数，1234 不是）。",
            "mainClass": "Test01",
            "refFiles": ["chapter02/src/Test01.java"],
            "stdin": "1221\n",
            "expectedContains": ["回文"],
            "xp": 80,
        },
        {
            "id": "lab-2-2",
            "unitId": 2,
            "title": "实训 2.2：百钱买百鸡",
            "mode": "console_oop",
            "prompt": "小鸡 1 元 3 只，公鸡 3 元 1 只，母鸡 5 元 1 只。用 100 元买 100 只鸡，使用嵌套 for 循环输出所有可行买法。",
            "mainClass": "Test02",
            "refFiles": ["chapter02/src/Test02.java"],
            "stdin": "",
            "expectedContains": ["公鸡", "母鸡", "小鸡"],
            "xp": 90,
        },
        {
            "id": "lab-2-3",
            "unitId": 2,
            "title": "实训 2.3：物流运费计算",
            "mode": "console_oop",
            "prompt": "根据用户输入体重与区域规则计算物流运费并输出总价。",
            "mainClass": "Test03",
            "refFiles": ["chapter02/src/Test03.java"],
            "stdin": "5\n",
            "expectedContains": [],
            "xp": 85,
        },
        {
            "id": "lab-3-1",
            "unitId": 3,
            "title": "实训 3.1：银行存取款（BankAccount）",
            "mode": "console_oop",
            "prompt": "创建 BankAccount 类（包含账号、余额属性以及存款、取款、查询余额方法），并在 BankApp 主类中完成测试。",
            "mainClass": "BankApp",
            "refFiles": ["chapter03/src/task01/BankAccount.java", "chapter03/src/task01/BankApp.java"],
            "oopChecks": [{"kind": "class", "name": "BankAccount"}],
            "stdin": "",
            "expectedContains": [],
            "xp": 100,
        },
        {
            "id": "lab-3-2",
            "unitId": 3,
            "title": "实训 3.2：手机类封装（Phone）",
            "mode": "console_oop",
            "prompt": "使用面向对象思想编写 Phone 类及测试主类 PhoneApp，模拟手机基本操作。",
            "mainClass": "PhoneApp",
            "refFiles": ["chapter03/src/task02/Phone.java", "chapter03/src/task02/PhoneApp.java"],
            "oopChecks": [{"kind": "class", "name": "Phone"}],
            "stdin": "",
            "expectedContains": [],
            "xp": 90,
        },
        {
            "id": "lab-3-3",
            "unitId": 3,
            "title": "实训 3.3：看书程序（Student & Book）",
            "mode": "console_oop",
            "prompt": "编写 Book 类和 Student 类，演示对象之间的方法交互调用。",
            "mainClass": "Task03App",
            "refFiles": ["chapter03/src/task03/Book.java", "chapter03/src/task03/Student.java", "chapter03/src/task03/Task03App.java"],
            "oopChecks": [{"kind": "class", "name": "Book"}, {"kind": "class", "name": "Student"}],
            "stdin": "",
            "expectedContains": [],
            "xp": 95,
        },
        {
            "id": "lab-4-1",
            "unitId": 4,
            "title": "实训 4.1：相机抽象类与多态工厂",
            "mode": "console_oop",
            "prompt": "定义抽象类 Camera（含私有属性 name/color 及抽象方法 getPic()），创建子类与打印接口并实现多态调用。",
            "mainClass": "Task01App",
            "refFiles": [
                "chapter04/src/task01/Camera.java",
                "chapter04/src/task01/Aigo.java",
                "chapter04/src/task01/Seagull.java",
                "chapter04/src/task01/Print.java",
                "chapter04/src/task01/PrintPic.java",
                "chapter04/src/task01/CameraFactory.java",
                "chapter04/src/task01/Task01App.java",
            ],
            "oopChecks": [{"kind": "abstract", "name": "Camera"}, {"kind": "interface", "name": "PrintPic"}],
            "stdin": "",
            "expectedContains": [],
            "xp": 120,
        },
        {
            "id": "lab-4-2",
            "unitId": 4,
            "title": "实训 4.2：智能手机接口多实现",
            "mode": "console_oop",
            "prompt": "使用继承与接口描述普通手机 OrdPhone 与智能手机 SmartPhone（实现上网 Net 接口）。",
            "mainClass": "Test",
            "refFiles": [
                "chapter04/src/task02/Phone.java",
                "chapter04/src/task02/Net.java",
                "chapter04/src/task02/OrdPhone.java",
                "chapter04/src/task02/SmartPhone.java",
                "chapter04/src/task02/Creat.java",
                "chapter04/src/task02/Test.java",
            ],
            "oopChecks": [{"kind": "interface", "name": "Net"}],
            "stdin": "",
            "expectedContains": [],
            "xp": 110,
        },
        {
            "id": "lab-5-1",
            "unitId": 5,
            "title": "实训 5.1：借记卡透支自定义异常",
            "mode": "console_oop",
            "prompt": "定义 DebitCard 与自定义异常 MoneyException，当取款余额不足时 throw 抛出异常并在主程序捕获。",
            "mainClass": "Task01App",
            "starterCode": """class MoneyException extends Exception {
    private String content;
    public MoneyException(String content) {
        super(content);
        this.content = content;
    }
    public String getContent() {
        return content;
    }
}

class DebitCard {
    private String accountNumber;
    private double money;
    public DebitCard(String accountNumber, double money) {
        this.accountNumber = accountNumber;
        this.money = money;
    }
    public String getAccountNumber() { return accountNumber; }
    public double getMoney() { return money; }
    public void setMoney(double money) { this.money = money; }
}

public class Task01App {
    public static void main(String[] args) {
        DebitCard card = new DebitCard("62212345", -1);
        try {
            if (card.getMoney() < 0) {
                throw new MoneyException("余额小于零");
            }
            System.out.println("当前余额: " + card.getMoney());
        } catch (MoneyException e) {
            System.out.println("成功捕获自定义异常: " + e.getContent());
        }
    }
}
""",
            "refFiles": ["chapter05/src/task01/MoneyException.java", "chapter05/src/task01/DebitCard.java", "chapter05/src/task01/Task01App.java"],
            "oopChecks": [{"kind": "extends", "name": "MoneyException", "parent": "Exception"}],
            "stdin": "",
            "expectedContains": ["余额小于零"],
            "xp": 100,
        },
        {
            "id": "lab-5-2",
            "unitId": 5,
            "title": "实训 5.2：登录校验异常",
            "mode": "console_oop",
            "prompt": "编写自定义 LoginException，对输入的用户名密码进行验证并捕获异常提示。",
            "mainClass": "Task02App",
            "refFiles": ["chapter05/src/task02/LoginException.java", "chapter05/src/task02/Task02App.java"],
            "oopChecks": [{"kind": "extends", "name": "LoginException", "parent": "Exception"}],
            "stdin": "admin\n123456\n",
            "expectedContains": [],
            "xp": 95,
        },
        {
            "id": "lab-5-3",
            "unitId": 5,
            "title": "实训 5.3：输入非法自定义异常",
            "mode": "console_oop",
            "prompt": "编写 InputException，拦截非法的数值输入并输出友好提示。",
            "mainClass": "Task03App",
            "refFiles": ["chapter05/src/task03/InputException.java", "chapter05/src/task03/Task03App.java"],
            "oopChecks": [{"kind": "extends", "name": "InputException", "parent": "Exception"}],
            "stdin": "10\n",
            "expectedContains": [],
            "xp": 90,
        },
        {
            "id": "lab-6-1",
            "unitId": 6,
            "title": "实训 6.1：手机号 11 位与纯数字校验",
            "mode": "console_oop",
            "prompt": "使用 String API 模拟手机号校验：判断是否为 11 位且全部为数字字符。",
            "mainClass": "TelephoneVerify",
            "refFiles": ["chapter06/src/task01/TelephoneVerify.java"],
            "stdin": "13812345678\n",
            "expectedContains": [],
            "xp": 90,
        },
        {
            "id": "lab-6-2",
            "unitId": 6,
            "title": "实训 6.2：数组数据统计",
            "mode": "console_oop",
            "prompt": "编写程序统计数组中对应数据的出现频次、最大值或平均值。",
            "mainClass": "Statistics",
            "refFiles": ["chapter06/src/task02/Statistics.java"],
            "stdin": "",
            "expectedContains": [],
            "xp": 85,
        },
        {
            "id": "lab-6-3",
            "unitId": 6,
            "title": "实训 6.3：随机验证码生成器",
            "mode": "console_oop",
            "prompt": "使用 Random 与 StringBuffer/StringBuilder 生成随机验证码并验证用户输入。",
            "mainClass": "VerificationCode",
            "refFiles": ["chapter06/src/task03/VerificationCode.java"],
            "stdin": "1234\n",
            "expectedContains": [],
            "xp": 95,
        },
        {
            "id": "lab-8-1",
            "unitId": 8,
            "title": "实训 8.1：IO 虚拟沙箱 — 复制 .java 文件",
            "mode": "io_sandbox",
            "prompt": "在沙箱虚拟目录 `src_dir` 中递归遍历所有 `.java` 文件并复制到 `dest_dir` 目录，输出复制文件总数。（系统自动将路径隔离在 temp_runs/virtual_fs 内，安全不触碰你的真实磁盘！）",
            "mainClass": "CopyJavaSandbox",
            "starterCode": """import java.io.*;

public class CopyJavaSandbox {
    static int count = 0;

    public static void main(String[] args) throws IOException {
        File src = new File("src_dir");
        File dest = new File("dest_dir");
        if (!dest.exists()) dest.mkdirs();
        copyJava(src, dest);
        System.out.println("复制完成，共复制 .java 文件数: " + count);
    }

    static void copyJava(File dir, File dest) throws IOException {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) {
                copyJava(f, dest);
            } else if (f.getName().endsWith(".java")) {
                File outFile = new File(dest, f.getName());
                try (FileInputStream in = new FileInputStream(f);
                     FileOutputStream out = new FileOutputStream(outFile)) {
                    byte[] buf = new byte[1024];
                    int len;
                    while ((len = in.read(buf)) != -1) {
                        out.write(buf, 0, len);
                    }
                }
                count++;
            }
        }
    }
}
""",
            "refFiles": ["chapter08/src/task01/CopyFoldersDemo.java"],
            "stdin": "",
            "expectedContains": ["复制"],
            "xp": 120,
        },
        {
            "id": "lab-8-2",
            "unitId": 8,
            "title": "实训 8.2：字符流读写 first.txt → second.txt",
            "mode": "io_sandbox",
            "prompt": "使用 FileReader / BufferedReader 读取虚拟目录中的 `first.txt`，打印其内容并写入 `second.txt`。",
            "mainClass": "CharStreamCopy",
            "starterCode": """import java.io.*;

public class CharStreamCopy {
    public static void main(String[] args) throws IOException {
        try (BufferedReader br = new BufferedReader(new FileReader("first.txt"));
             BufferedWriter bw = new BufferedWriter(new FileWriter("second.txt"))) {
            String line;
            while ((line = br.readLine()) != null) {
                System.out.println(line);
                bw.write(line);
                bw.newLine();
            }
        }
    }
}
""",
            "refFiles": ["chapter08/src/task02/FileUtil.java"],
            "stdin": "",
            "expectedContains": ["Java"],
            "xp": 100,
        },
        {
            "id": "lab-11-1",
            "unitId": 11,
            "title": "实训 11.1：ebook 图书表 JDBC 增删改查",
            "mode": "jdbc_sandbox",
            "prompt": "基于内嵌 H2（MySQL 兼容模式）数据库，使用 `SandboxDB.getConnection()` 或 `SandboxDB.getDataSource()` 对 `book` 表完成：① 查询全部图书并打印；② 新增 1 条图书；③ 将《Java 基础入门（第2 版）》价格修改为 69.0；④ 删除 id=1 的图书。运行后右侧实时展示数据表前后对比！",
            "mainClass": "BookJdbcDemo",
            "starterCode": """import java.sql.*;
import javacombat.judge.SandboxDB;

public class BookJdbcDemo {
    public static void main(String[] args) throws Exception {
        try (Connection conn = SandboxDB.getConnection()) {
            // 1. 新增一条图书记录
            try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO book(id, name, press, author, pagination, price, uploadtime) VALUES (?, ?, ?, ?, ?, ?, CURRENT_DATE)")) {
                ps.setInt(1, 4);
                ps.setString(2, "Java核心技术卷I");
                ps.setString(3, "机械工业出版社");
                ps.setString(4, "凯·S·霍斯特曼");
                ps.setInt(5, 720);
                ps.setDouble(6, 119.00);
                ps.executeUpdate();
            }

            // 2. 修改 id=3 图书价格为 69.0
            try (PreparedStatement ps = conn.prepareStatement("UPDATE book SET price = ? WHERE id = ?")) {
                ps.setDouble(1, 69.00);
                ps.setInt(2, 3);
                ps.executeUpdate();
            }

            // 3. 删除 id=1 的图书
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM book WHERE id = ?")) {
                ps.setInt(1, 1);
                ps.executeUpdate();
            }

            // 4. 查询并输出全部图书
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT id, name, price FROM book ORDER BY id")) {
                while (rs.next()) {
                    System.out.println(rs.getInt("id") + " | " + rs.getString("name") + " | ¥" + rs.getDouble("price"));
                }
            }
        }
    }
}
""",
            "refFiles": ["chapter11/src/task/Book.java", "chapter11/src/task/BookManagement.java"],
            "stdin": "",
            "expectedContains": ["Java核心技术"],
            "xp": 140,
        },
        {
            "id": "lab-12-1",
            "unitId": 12,
            "title": "实训 12.1：Swing 简易计算器窗口",
            "mode": "swing_sandbox",
            "prompt": "使用 JFrame、JTextField(8)、JButton 与布局管理器构建计算器界面，并绑定 ActionListener 事件监听。点击【在桌面弹出真实窗口】可亲眼预览！",
            "mainClass": "MiniCalcFrame",
            "starterCode": """import javax.swing.*;
import java.awt.*;

public class MiniCalcFrame extends JFrame {
    public MiniCalcFrame() {
        setTitle("JavaCombat 简易计算器");
        setSize(320, 220);
        setLayout(new BorderLayout(8, 8));

        JTextField display = new JTextField(8);
        add(display, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(2, 3, 6, 6));
        String[] keys = {"1", "2", "+", "3", "=", "C"};
        for (String k : keys) {
            JButton btn = new JButton(k);
            btn.addActionListener(e -> {
                if ("C".equals(k)) display.setText("");
                else if ("=".equals(k)) display.setText("3");
                else display.setText(display.getText() + k);
            });
            grid.add(btn);
        }
        add(grid, BorderLayout.CENTER);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
    }

    public static void main(String[] args) {
        MiniCalcFrame f = new MiniCalcFrame();
        f.setVisible(true);
    }
}
""",
            "refFiles": ["chapter12/src/task01/CalculatorFrame.java"],
            "stdin": "",
            "expectedContains": [],
            "xp": 120,
        },
        {
            "id": "lab-12-2",
            "unitId": 12,
            "title": "实训 12.2：Swing 图书录入表单",
            "mode": "swing_sandbox",
            "prompt": "使用 JLabel、JTextField、JButton（清空/添加）搭建图书录入窗体并实现清空按钮事件。",
            "mainClass": "BookInputFrame",
            "starterCode": """import javax.swing.*;
import java.awt.*;

public class BookInputFrame extends JFrame {
    public BookInputFrame() {
        setTitle("添加图书");
        setSize(360, 200);
        setLayout(new GridLayout(3, 2, 8, 8));

        JTextField nameField = new JTextField(8);
        JTextField priceField = new JTextField(8);
        add(new JLabel("图书名称："));
        add(nameField);
        add(new JLabel("图书价格："));
        add(priceField);

        JButton clearBtn = new JButton("清空");
        clearBtn.addActionListener(e -> {
            nameField.setText("");
            priceField.setText("");
        });
        JButton addBtn = new JButton("添加");
        addBtn.addActionListener(e -> System.out.println("添加图书: " + nameField.getText()));
        add(clearBtn);
        add(addBtn);
    }

    public static void main(String[] args) {
        new BookInputFrame().setVisible(true);
    }
}
""",
            "refFiles": ["chapter12/src/task02/BookFrame.java"],
            "stdin": "",
            "expectedContains": [],
            "xp": 120,
        },
        {
            "id": "lab-12-3",
            "unitId": 12,
            "title": "实训 12.3：Swing 模拟登录窗口",
            "mode": "swing_sandbox",
            "prompt": "参考 LoginFrame 设计包含账号、密码输入框与登录按钮的 Swing 窗口并绑定事件监听。",
            "mainClass": "SimpleLoginFrame",
            "starterCode": """import javax.swing.*;
import java.awt.*;

public class SimpleLoginFrame extends JFrame {
    public SimpleLoginFrame() {
        setTitle("用户登录");
        setSize(320, 180);
        setLayout(new FlowLayout());

        JTextField userField = new JTextField(12);
        JPasswordField pwdField = new JPasswordField(12);
        JButton loginBtn = new JButton("登录");
        JLabel status = new JLabel("请输入账号密码");

        loginBtn.addActionListener(e -> status.setText("欢迎, " + userField.getText()));
        add(new JLabel("账号:"));
        add(userField);
        add(new JLabel("密码:"));
        add(pwdField);
        add(loginBtn);
        add(status);
    }

    public static void main(String[] args) {
        new SimpleLoginFrame().setVisible(true);
    }
}
""",
            "refFiles": ["chapter12/src/task03/LoginFrame.java"],
            "stdin": "",
            "expectedContains": [],
            "xp": 110,
        },
    ]

    for spec in lab_specs:
        ref_bundle = []
        for rf in spec["refFiles"]:
            content = load_java(rf)
            if content:
                ref_bundle.append({"filename": os.path.basename(rf), "content": content})
        primary_code = spec.get("starterCode") or (
            "\n\n".join(f["content"] for f in ref_bundle) if len(ref_bundle) == 1 else
            "\n\n".join(
                re.sub(r"\bpublic\s+(class|interface|abstract\s+class)\s+", r"\1 ", f["content"])
                if not f["filename"].startswith(spec["mainClass"]) else f["content"]
                for f in ref_bundle
            )
        )
        # Ensure clean single-file runnable version for browser editor
        parsons = generate_parsons_from_code(primary_code)
        skeleton = make_skeleton(primary_code)
        labs.append({
            "id": spec["id"],
            "unitId": spec["unitId"],
            "title": spec["title"],
            "sourceType": "unit_lab",
            "mode": spec["mode"],
            "prompt": spec["prompt"],
            "mainClass": spec["mainClass"],
            "referenceFiles": ref_bundle,
            "solutionCode": primary_code,
            "skeletonCode": skeleton,
            "parsons": parsons,
            "oopChecks": spec.get("oopChecks", []),
            "stdin": spec.get("stdin", ""),
            "expectedContains": spec.get("expectedContains", []),
            "xp": spec.get("xp", 90),
            "isExtension": False,
        })

    # Add curated exam coding questions as playable labs (deduplicated by variantGroupId)
    seen_groups = set()
    for q in exam_coding_questions:
        g = q["variantGroupId"]
        if g in seen_groups:
            continue
        seen_groups.add(g)
        ref = q.get("referenceCode") or ""
        if not ref:
            if "Animal" in q["stem"] and "Bird" in q["stem"]:
                ref = """interface Animal {
    void run();
}
class Bird implements Animal {
    public void run() { System.out.println("鸟儿在飞..."); }
}
class Fish implements Animal {
    public void run() { System.out.println("鱼儿在游..."); }
}
public class AnimalTest {
    public static void main(String[] args) {
        Animal b = new Bird();
        Animal f = new Fish();
        b.run();
        f.run();
    }
}"""
            elif "矩形" in q["stem"] and "长方体" in q["stem"]:
                ref = """class Rect {
    double length, width;
    Rect(double l, double w) { this.length = l; this.width = w; }
    double area() { return length * width; }
}
class Box extends Rect {
    double height;
    Box(double l, double w, double h) { super(l, w); this.height = h; }
    double volume() { return area() * height; }
}
public class BoxTest {
    public static void main(String[] args) {
        Box b = new Box(3, 4, 5);
        System.out.println("底面积: " + b.area());
        System.out.println("体积: " + b.volume());
    }
}"""
            elif "IShape" in q["stem"] or "Shape" in q["stem"]:
                ref = """interface IShape {
    double area();
}
class Square implements IShape {
    double side;
    Square(double s) { this.side = s; }
    public double area() { return side * side; }
}
class Circle implements IShape {
    double r;
    Circle(double r) { this.r = r; }
    public double area() { return Math.PI * r * r; }
}
public class ShapeTest {
    public static void main(String[] args) {
        IShape s1 = new Square(4);
        IShape s2 = new Circle(2);
        System.out.printf("正方形面积: %.2f%n", s1.area());
        System.out.printf("圆形面积: %.2f%n", s2.area());
    }
}"""
            elif "USB" in q["stem"]:
                ref = """interface USB {
    void service();
}
class UDisk implements USB {
    public void service() { System.out.println("U盘正在传输数据..."); }
}
class Mouse implements USB {
    public void service() { System.out.println("鼠标已就绪..."); }
}
public class ComputerTest {
    public static void main(String[] args) {
        USB u = new UDisk();
        USB m = new Mouse();
        u.service();
        m.service();
    }
}"""
            elif "first.txt" in q["stem"]:
                ref = """import java.io.*;
public class FirstTxtTest {
    public static void main(String[] args) throws IOException {
        try (BufferedReader br = new BufferedReader(new FileReader("first.txt"))) {
            String line;
            while ((line = br.readLine()) != null) {
                System.out.println(line);
            }
        }
    }
}"""
            else:
                ref = """public class ExamPractice {
    public static void main(String[] args) {
        System.out.println("请根据题干要求实现完整类和主方法");
    }
}"""

        main_m = re.search(r"public\s+class\s+(\w+)", ref)
        main_cls = main_m.group(1) if main_m else "ExamPractice"
        mode = "io_sandbox" if ("first.txt" in q["stem"] or "d:\\" in q["stem"].lower()) else "console_oop"
        labs.append({
            "id": f"exam-lab-{q['id']}",
            "unitId": q["unitId"],
            "title": f"真题编程 ({q['source']})：{q['stem'][:22]}...",
            "sourceType": "exam",
            "sourceQuestionId": q["id"],
            "mode": mode,
            "prompt": q["stem"],
            "images": q.get("images", []),
            "mainClass": main_cls,
            "referenceFiles": [{"filename": f"{main_cls}.java", "content": ref}],
            "solutionCode": ref,
            "skeletonCode": make_skeleton(ref),
            "parsons": generate_parsons_from_code(ref),
            "oopChecks": [],
            "stdin": "",
            "expectedContains": [],
            "xp": 110,
            "isExtension": False,
        })
    return labs


def main() -> None:
    DATA_DIR.mkdir(parents=True, exist_ok=True)
    MEDIA_DIR.mkdir(parents=True, exist_ok=True)
    # Clean stale media files before fresh extract
    for old in MEDIA_DIR.glob("*"):
        if old.is_file():
            old.unlink()

    all_questions: List[Dict[str, Any]] = []
    all_papers: List[Dict[str, Any]] = []

    for n in (1, 2, 3):
        qs, p = parse_paper_1_2_3(n)
        all_questions.extend(qs)
        all_papers.append(p)

    for n in (4, 5, 6, 7, 8, 9):
        qs, p = parse_paper_4_to_9(n)
        all_questions.extend(qs)
        all_papers.append(p)

    qs10, p10 = parse_paper_10()
    all_questions.extend(qs10)
    all_papers.append(p10)

    qs11, p11 = parse_doc_paper(11, DOC11_ANSWERS)
    all_questions.extend(qs11)
    all_papers.append(p11)

    qs12, p12 = parse_doc_paper(12, DOC12_ANSWERS)
    all_questions.extend(qs12)
    all_papers.append(p12)

    ut_qs, ut_papers = parse_unit_tests()
    all_questions.extend(ut_qs)
    all_papers.extend(ut_papers)

    exam_coding = [q for q in all_questions if q["type"] == "coding"]
    labs = build_labs(exam_coding)

    # Stats summary
    by_type: Dict[str, int] = {}
    by_unit: Dict[str, int] = {}
    missing_ans = []
    for q in all_questions:
        by_type[q["type"]] = by_type.get(q["type"], 0) + 1
        by_unit[str(q["unitId"])] = by_unit.get(str(q["unitId"]), 0) + 1
        if q["type"] in ("mcq", "tf", "fill", "bug_hunt", "code_trace"):
            if q["answer"] is None or q["answer"] == "":
                missing_ans.append({"id": q["id"], "source": q["source"], "type": q["type"], "stem": q["stem"][:50]})

    media_count = len(list(MEDIA_DIR.glob("*")))
    report = {
        "totalQuestions": len(all_questions),
        "totalPapers": len(all_papers),
        "examPapers": sum(1 for p in all_papers if p["kind"] == "exam"),
        "unitTestPapers": sum(1 for p in all_papers if p["kind"] == "unit_test"),
        "unitTestQuestions": len(ut_qs),
        "totalLabs": len(labs),
        "unitLabs": sum(1 for l in labs if l["sourceType"] == "unit_lab"),
        "examCodingLabs": sum(1 for l in labs if l["sourceType"] == "exam"),
        "mediaFiles": media_count,
        "byType": by_type,
        "byUnit": by_unit,
        "uniqueVariantGroups": len({q["variantGroupId"] for q in all_questions}),
        "missingAnswersCount": len(missing_ans),
        "missingAnswersSample": missing_ans[:20],
    }

    (DATA_DIR / "question-bank.json").write_text(json.dumps(all_questions, ensure_ascii=False, indent=2), encoding="utf-8")
    (DATA_DIR / "papers.json").write_text(json.dumps(all_papers, ensure_ascii=False, indent=2), encoding="utf-8")
    (DATA_DIR / "labs.json").write_text(json.dumps(labs, ensure_ascii=False, indent=2), encoding="utf-8")
    (DATA_DIR / "ingest-report.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")

    print(json.dumps(report, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
