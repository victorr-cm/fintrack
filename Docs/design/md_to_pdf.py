"""Converts the project's Markdown docs to PDF (Markdown -> HTML -> headless Chrome).

Usage: python3 md_to_pdf.py <Group_##_Project dir>   (needs: pip install markdown)
Writes Docs/pdf/<name>.pdf for every doc listed in DOCS.
"""
import html
import subprocess
import sys
import tempfile
from pathlib import Path

import markdown

ROOT = Path(sys.argv[1]).resolve()
OUT = ROOT / "Docs" / "pdf"
CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"

DOCS = ["CONTEXT.md", "Docs/HANDOVER_Person2.md"] + sorted(
    str(p.relative_to(ROOT)) for p in (ROOT / "Docs" / "design").rglob("*.md"))

CSS = """
@page { size: A4; margin: 2cm; }
body { font-family: -apple-system, "Segoe UI", Helvetica, Arial, sans-serif; font-size: 10pt;
       line-height: 1.45; color: #1a1a1a; }
h1 { font-size: 18pt; color: #1F3A5F; border-bottom: 2px solid #1F3A5F; padding-bottom: 4px; }
h2 { font-size: 13pt; color: #1F3A5F; margin-top: 18px; }
h3 { font-size: 11pt; color: #1F3A5F; }
table { border-collapse: collapse; width: 100%; margin: 8px 0; font-size: 8.5pt; page-break-inside: auto; }
tr { page-break-inside: avoid; }
th, td { border: 1px solid #b8c4d4; padding: 4px 6px; text-align: left; vertical-align: top; }
th { background: #DCE6F1; }
code { font-family: Menlo, Consolas, monospace; font-size: 8.5pt; background: #f2f4f7; padding: 0 2px; }
pre { background: #f2f4f7; padding: 8px; border-radius: 4px; white-space: pre-wrap; font-size: 7pt; }
pre code { background: none; padding: 0; font-size: 7pt; }
img { max-width: 100%; }
blockquote { border-left: 3px solid #1F3A5F; margin-left: 0; padding-left: 10px; color: #444; }
.footer { margin-top: 24px; font-size: 7.5pt; color: #888; }
"""

OUT.mkdir(parents=True, exist_ok=True)
with tempfile.TemporaryDirectory() as tmp:
    for rel in DOCS:
        src = ROOT / rel
        body = markdown.markdown(src.read_text(encoding="utf-8"),
                                 extensions=["tables", "fenced_code", "sane_lists"])
        page = (f"<!doctype html><html><head><meta charset='utf-8'><title>{html.escape(src.stem)}</title>"
                f"<base href='{src.parent.as_uri()}/'><style>{CSS}</style></head><body>{body}"
                f"<div class='footer'>FinTrack · CS3383 Group Project · source: {html.escape(rel)}</div>"
                f"</body></html>")
        html_file = Path(tmp) / (src.stem + ".html")
        html_file.write_text(page, encoding="utf-8")
        pdf = OUT / (src.stem + ".pdf")
        subprocess.run([CHROME, "--headless", "--disable-gpu", "--no-pdf-header-footer",
                        f"--print-to-pdf={pdf}", html_file.as_uri()],
                       check=True, capture_output=True)
        print(pdf.relative_to(ROOT))
