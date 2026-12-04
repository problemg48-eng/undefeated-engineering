"""Local HTTP API and static frontend server."""
from __future__ import annotations
import base64, json, mimetypes, os
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import unquote, urlparse
from . import core

WEB = Path(__file__).resolve().parents[2] / "web"

class Handler(BaseHTTPRequestHandler):
    server_version = "UE/0.1"
    def send_json(self, status, data):
        body = json.dumps(data, ensure_ascii=False).encode()
        self.send_response(status); self.send_header("Content-Type", "application/json; charset=utf-8"); self.send_header("Content-Length", str(len(body))); self.send_header("Cache-Control", "no-store"); self.end_headers(); self.wfile.write(body)
    def body(self):
        length = int(self.headers.get("Content-Length", "0"))
        if length > core.MAX_UPLOAD * 2: raise ValueError("Request too large.")
        return json.loads(self.rfile.read(length) or b"{}")
    def do_GET(self):
        path = urlparse(self.path).path
        if path == "/api/health": return self.send_json(200, {"status":"ok", "workspace":str(core.ROOT)})
        if path == "/api/projects": return self.send_json(200, {"projects":core.list_projects()})
        if path == "/api/providers": return self.send_json(200, {"providers":core.providers()})
        if path == "/api/events":
            with core.db() as conn: rows = conn.execute("SELECT * FROM events ORDER BY id DESC LIMIT 100").fetchall()
            return self.send_json(200, {"events":[{**dict(r), "detail":json.loads(r["detail"])} for r in rows]})
        target = (WEB / ("index.html" if path == "/" else unquote(path).lstrip("/"))).resolve()
        if WEB.resolve() not in target.parents and target != WEB.resolve(): return self.send_json(403,{"error":"Forbidden"})
        if target.is_file():
            data=target.read_bytes(); self.send_response(200); self.send_header("Content-Type",mimetypes.guess_type(target.name)[0] or "application/octet-stream"); self.send_header("Content-Length",str(len(data))); self.end_headers(); self.wfile.write(data)
        else: self.send_json(404,{"error":"Not found"})
    def do_POST(self):
        try:
            data=self.body(); path=urlparse(self.path).path
            if path == "/api/projects": return self.send_json(201, core.create_project(data.get("name",""),data.get("kind","python-cli")))
            if path == "/api/rea/analyze": return self.send_json(200, core.analyze_file(data.get("name","upload.bin"),base64.b64decode(data.get("content_base64",""),validate=True)))
            if path == "/api/code/validate": return self.send_json(200,core.validate_python(data.get("source","")))
            if path == "/api/execution/run": return self.send_json(200,core.execute_python(data.get("project_id",""),data.get("file",""),data.get("approved") is True))
            if path == "/api/oracle/forecast": return self.send_json(200,{"topic":data.get("topic",""),"forecast":None,"confidence":None,"horizon":data.get("horizon","unspecified"),"evidence":data.get("sources",[]),"assumptions":["No live research connector is configured."],"uncertainty":"No prediction made. Supply verifiable sources or configure a research provider."})
            return self.send_json(404,{"error":"Unknown API route"})
        except PermissionError as exc: return self.send_json(403,{"error":str(exc)})
        except (ValueError,KeyError,TypeError) as exc: return self.send_json(400,{"error":str(exc)})
        except Exception as exc:
            self.log_error("Unhandled request error: %s",exc); return self.send_json(500,{"error":"Internal server error"})

def main():
    address=os.environ.get("UE_HOST","127.0.0.1"); port=int(os.environ.get("UE_PORT","8000")); core.ROOT.mkdir(parents=True,exist_ok=True)
    print(f"UE API listening at http://{address}:{port} (workspace: {core.ROOT})",flush=True)
    ThreadingHTTPServer((address,port),Handler).serve_forever()
if __name__ == "__main__": main()
