"""Verify the ingested question bank, papers, labs, and media files."""
from __future__ import annotations

import json
import sys
from pathlib import Path

DATA_DIR = Path(__file__).resolve().parent.parent.parent / "data"


def main() -> int:
    report = json.loads((DATA_DIR / "ingest-report.json").read_text(encoding="utf-8"))
    questions = json.loads((DATA_DIR / "question-bank.json").read_text(encoding="utf-8"))
    papers = json.loads((DATA_DIR / "papers.json").read_text(encoding="utf-8"))
    labs = json.loads((DATA_DIR / "labs.json").read_text(encoding="utf-8"))

    checks = [
        ("unit_test_questions == 135", report["unitTestQuestions"] == 135, report["unitTestQuestions"]),
        ("examPapers == 12", report["examPapers"] == 12, report["examPapers"]),
        ("unitTestPapers == 9", report["unitTestPapers"] == 9, report["unitTestPapers"]),
        ("papers >= 21", len(papers) >= 21, len(papers)),
        ("mediaFiles >= 170", report["mediaFiles"] >= 170, report["mediaFiles"]),
        ("labs >= 20", len(labs) >= 20, len(labs)),
        ("missingAnswersCount == 0", report["missingAnswersCount"] == 0, report["missingAnswersCount"]),
    ]

    # Validate all paper questionIds exist in question-bank
    q_ids = {q["id"] for q in questions}
    orphan_refs = []
    for p in papers:
        for qid in p["questionIds"]:
            if qid not in q_ids:
                orphan_refs.append((p["id"], qid))
    checks.append(("orphan_paper_refs == 0", len(orphan_refs) == 0, len(orphan_refs)))

    # Validate all referenced media files exist on disk
    missing_media = []
    for q in questions:
        for m in q.get("images", []):
            name = m.replace("/media/", "")
            if not (DATA_DIR / "media" / name).exists():
                missing_media.append(m)
    checks.append(("missing_media_refs == 0", len(missing_media) == 0, len(missing_media)))

    ok = True
    print("=== JAVACOMBAT BANK VERIFICATION ===")
    for label, passed, val in checks:
        status = "PASS" if passed else "FAIL"
        print(f"  [{status}] {label} (actual={val})")
        if not passed:
            ok = False

    if report["missingAnswersCount"] > 0:
        print("\nMissing answer samples:")
        for item in report["missingAnswersSample"]:
            print(" ", item)

    print("\nSummary:", f"questions={len(questions)}, papers={len(papers)}, labs={len(labs)}, media={report['mediaFiles']}")
    print("RESULT:", "PASS" if ok else "FAIL")
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
