from probe import *
import threading,http.client
s=ThreadingHTTPServer(('127.0.0.1',0),Handler)
threading.Thread(target=s.serve_forever,daemon=True).start()
def get(path,headers={},method='GET'):
    c=http.client.HTTPConnection(*s.server_address,timeout=5)
    c.request(method,'/'+path,headers=headers)
    return c.getresponse()
try:
    for p,_,d,_ in cases:
        r=get(p,method='HEAD' if p in ('resume','restart','drop') else 'GET')
        assert r.status==(302 if p=='go' else 200)
        assert r.getheader('Content-Disposition','')==d
        if p=='go':assert r.getheader('Location')=='/utf8'
        elif p=='unknown':assert r.getheader('Content-Length') is None
        if r.getheader('Content-Type')=='application/pdf':assert r.read()==pdf()
        r.close()
    r=get('resume',{'Range':'bytes=1024-2047'})
    assert r.status==206 and r.read()==blob[1024:2048]
    assert get('restart',{'Range':'bytes=1024-'},'HEAD').status==200
    assert get('resume',{'Range':'bytes=99999999-'}).status==416
    import probe
    probe.time=type('Fast',(),{'sleep':lambda _:None})
    try:get('drop').read();raise AssertionError()
    except http.client.IncompleteRead as e:
        assert len(e.partial)==len(blob)//4
        assert e.partial+get('drop',{'Range':f'bytes={len(e.partial)}-'}).read()==blob
    print('11 routes OK; 206, 200, 416, disconnect and byte-for-byte recovery OK')
finally:s.shutdown();s.server_close()
