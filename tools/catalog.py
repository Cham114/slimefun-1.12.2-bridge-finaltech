"""Offline extraction for the supplied 3.1 build. Run dump.py first. Never loaded by the plugin."""
from pathlib import Path
import re,collections
here=Path(__file__).resolve().parent
lang=next(here.parents[3].glob('1.21.11*/粘液*/server/plugins/FinalTECH-Changed/language/zh-CN.yml')).read_text(encoding='utf8')
names={a:re.sub(r'\{color:[^}]+\}|&[a-f0-9k-or]|§[a-f0-9k-or]', '',b.strip("'\"")) for a,b in re.findall(r'^  (\w+):\n    name: (.*)$',lang.split('items:\n',1)[-1],re.M)}
def groups(src):
    s=(here/('FinalTech'+src+'.txt')).read_text(encoding='utf8').split('static {};')[-1]
    start=0
    for m in re.finditer(r'^putstatic (\w+):',s,re.M):
        yield m[1],s[start:m.start()]; start=m.end()
def field(pattern,s):
    m=re.search(pattern,s);return m[1] if m else ''
def literal(s):
    n=re.search(r'(?:iconst_|[bs]ipush +|ldc(?:_w)? int )(\d+)',s);return int(n[1]) if n else 1
ids={}; materials={}
for k,s in groups('ItemStacks'):
    ids[k]=field(r'String (_FINALTECH_\w+)',s); materials[k]=field(r'getstatic Material\.(\w+)',s) or 'PLAYER_HEAD'
recipes={}
for k,s in groups('Recipes'):
    r=[]
    for part in s.split('aastore')[:-1]:
        m=re.search(r'getstatic (Material|FinalTechItemStacks|SlimefunItems)\.(\w+):[^;]+;',part)
        if m:
            t={'Material':'','FinalTechItemStacks':'@','SlimefunItems':'$'}[m[1]]+m[2]
            n=literal(part[m.end():]);t+=('*'+str(n)) if n>1 else ''
        elif 'aconst_null' in part:t='-'
        else:t='?'
        r.append(t)
    recipes[k]=r
rows=[]
for k,s in groups('Items'):
    first=field(r'getstatic FinalTechItemStacks\.(\w+)',s)
    if not first: continue
    rt=field(r'getstatic (?:RecipeType|FinalTechRecipeTypes)\.(\w+)',s) or 'SPECIAL'
    rid=field(r'getstatic FinalTechRecipes\.(\w+)',s)
    n=literal(s.split('getstatic FinalTechRecipes.')[-1]) if 'ItemStackUtil.cloneItem:' in s else 1
    id=ids[first]; r=recipes.get(rid,[])
    rows.append('\t'.join([id or '?'+first,names.get(id,'?'),materials[first],rt,str(n),' '.join(r)]))
(here/'catalog.tsv').write_text('\n'.join(rows)+'\n',encoding='utf8')
print(len(rows),collections.Counter(x.split('\t')[3] for x in rows))
active=['GEARWHEEL','BEDROCK_CRAFT_TABLE','ORDERED_DUST_FACTORY_DIRT','ORDERED_DUST_FACTORY_STONE','UNORDERED_DUST','ORDERED_DUST','WATER_CARD','LAVA_CARD','MILK_CARD','BASIC_GENERATOR','ADVANCED_GENERATOR','CARBONADO_GENERATOR','NORMAL_STORAGE_UNIT','DIVIDED_STORAGE_UNIT','RANDOM_OUTPUT_STORAGE_UNIT','RANDOM_ACCESS_STORAGE_UNIT']
active.extend(x.split('\t')[0][11:] for x in rows if x.startswith('_FINALTECH_MANUAL_') and 'BEDROCK_CRAFT_TABLE' in x)
active.append('CRUCIBLE')
byid={x.split('\t')[0]:x for x in rows}
recipes=[byid['_FINALTECH_'+x] for x in active]
for x in recipes:
    i,label,mat,recipe,qty,inputs=x.split('\t'); assert '?' not in x and len(inputs.split()) in (0,9)
    assert all(t[1:] in active for t in inputs.split() if t.startswith('@'))
    print(i,mat,recipe)
(here.parent/'src/main/resources/recipes.tsv').write_text('\n'.join(recipes)+'\n',encoding='utf8')
