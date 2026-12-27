import json,urllib.request
def g(u): return json.loads(urllib.request.urlopen(urllib.request.Request(u,headers={'User-Agent':'content-import/1.0'}),timeout=60).read())
o={l:g(f'https://hadeethenc.com/api/v1/categories/list/?language={l}') for l in('en','bn','ar')}
json.dump(o,open('screens/cats.json','w'),ensure_ascii=False)
