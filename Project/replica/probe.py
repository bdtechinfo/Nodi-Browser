"""Local synthetic download cases. Python 3, no dependencies."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import quote, urlsplit
import time, re, csv, sys, hashlib

def pdf():
    data = b'%PDF-1.4\n'
    offsets = []
    stream = b'BT /F1 18 Tf 40 740 Td (Download test 15.4.1.1417) Tj ET'
    for item in [b'<< /Type /Catalog /Pages 2 0 R >>',
                 b'<< /Type /Pages /Count 1 /Kids [3 0 R] >>',
                 b'<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>',
                 b'<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
                 b'<< /Length %d >>\nstream\n'%len(stream)+stream+b'\nendstream']:
        offsets.append(len(data))
        data += b'%d 0 obj\n'%len(offsets)+item+b'\nendobj\n'
    pos=len(data)
    return data+b'xref\n0 6\n0000000000 65535 f \n'+b''.join(b'%010d 00000 n \n'%n for n in offsets)+b'trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n%d\n%%%%EOF\n'%pos

bn='বাংলা নোটিশ.pdf'
cases=[
 ('direct.pdf','URL only','', 'direct.pdf'),
 ('inline.pdf','Inline PDF','inline','inline.pdf'),
 ('get','Attachment','attachment; filename="notice.pdf"','notice.pdf'),
 ('utf8','UTF-8 over fallback','attachment; filename="fallback.pdf"; filename*=UTF-8\'\''+quote(bn),bn),
 (quote(bn),'Encoded URL','attachment',bn),
 ('go','Redirect to UTF-8','',bn),
 ('duplicate','Tap twice / check replacement','attachment; filename="notice.pdf"','notice.pdf'),
 ('unknown','No Content-Length','attachment; filename="unknown.pdf"','unknown.pdf'),
 ('resume','Pause and resume / 206','attachment; filename="resume.bin"','resume.bin'),
 ('restart','No Range support / 200','attachment; filename="restart.bin"','restart.bin'),
 ('drop','Disconnect at 25% / retry','attachment; filename="drop.bin"','drop.bin')]
blob=bytes(range(256))*32768
class Handler(BaseHTTPRequestHandler):
    def do_HEAD(self): self.do_GET()
    def do_GET(self):
        path=urlsplit(self.path).path[1:]
        head=self.command=='HEAD'
        if not path:
            body=('<meta name="viewport" content="width=device-width"><title>Download tests</title><h2>UC 15.4.1.1417</h2>'+''.join(f'<p><a href="/{p}">{i}. {label}</a></p>' for i,(p,label,_,_) in enumerate(cases,1))).encode()
            self.send_response(200); self.send_header('Content-Type','text/html');self.end_headers()
            if not head:self.wfile.write(body)
            return
        if path=='go':
            self.send_response(302);self.send_header('Location','/utf8');self.end_headers();return
        if path not in dict((p,d) for p,_,d,_ in cases):return self.send_error(404)
        disp=next(d for p,_,d,_ in cases if p==path)
        large=path in ('resume','restart','drop')
        body=blob if large else pdf()
        n=len(body)
        r=re.fullmatch(r'bytes=(\d+)-(\d*)',self.headers.get('Range','')) if path in ('resume','drop') else None
        start=int(r[1]) if r else 0
        end=min(n,int(r[2])+1) if r and r[2] else n
        if start>=end:
            self.send_response(416);self.send_header('Content-Range',f'bytes */{n}');self.end_headers();return
        self.send_response(206 if r else 200)
        if r:self.send_header('Content-Range',f'bytes {start}-{end-1}/{n}')
        if path in ('resume','drop'):self.send_header('Accept-Ranges','bytes')
        self.send_header('Content-Type','application/octet-stream' if large else 'application/pdf')
        self.send_header('Cache-Control','no-store')
        self.send_header('ETag','"'+hashlib.sha256(body).hexdigest()+'"')
        if disp:self.send_header('Content-Disposition',disp)
        if path!='unknown':self.send_header('Content-Length',str(end-start))
        self.end_headers()
        if head:return
        if path=='drop' and not r:end=n//4
        try:
            for j in range(start,end,65536):
                self.wfile.write(body[j:min(j+65536,end)])
                if large:time.sleep(.125)
        except (BrokenPipeError,ConnectionResetError):pass
if __name__=='__main__':
    if '--csv' in sys.argv:
        w=csv.writer(sys.stdout)
        w.writerow(['ID','Action','HTTP name candidate','UC popup','UC displayed name','Disk name','UC status','Replica result'])
        for i,(_,label,_,name) in enumerate(cases,1):w.writerow([i,label,name,'','','','',''])
    else:ThreadingHTTPServer(('127.0.0.1',8765),Handler).serve_forever()
