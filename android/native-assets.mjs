import {puzzle} from './web/world.mjs'
import fs from 'node:fs'
import path from 'node:path'
import ts from '../client/node_modules/typescript/lib/typescript.js'
import {fileURLToPath} from 'node:url'
process.chdir(fileURLToPath(new URL('.',import.meta.url)))
const target='build/native'
const read=p=>fs.readFileSync(p,'utf8')
const write=(p,text)=>fs.writeFileSync(target+'/'+p,text)
fs.mkdirSync(target,{recursive:true})
const art=[process.env.JAVACOMBAT_ASSETS_DIR,'../assets/coco-assets','E:/JavaCombat/app/assets/coco-assets','build/mobile/coco-assets'].find(p=>p&&fs.existsSync(p+'/pages/play/duck_anya.png'))
if(!art)throw Error('Missing coco-assets')
for(const name of ['play','courses/banners'])fs.cpSync(path.join(art,'pages',name),target+'/coco-assets/pages/'+name,{recursive:true})
fs.cpSync('../data/media',target+'/media',{recursive:true})
for(const name of ['labs','arena-levels','question-bank','papers']){
 const rows=JSON.parse(read('../data/'+name+'.json'))
 if(name==='arena-levels')for(const row of rows)row.parsons=puzzle(row)
 write(name+'.json',JSON.stringify(rows))
}
const c=JSON.parse(read('../data/curriculum.json'))
write('catalog.json',JSON.stringify([...c.mainline,...c.extensions].map(u=>({...u,title:u.title.split('·').pop().trim()}))))
// Only the bounded teaching interpreter runs on Rhino. No DOM, Java bridge or UI scripts.
const js=(read('web/world.mjs')+'\n'+read('web/java.mjs').split('\n').slice(1).join('\n')).replaceAll('export ','').replace('/gu\n','/g\n').replace('/gu\r\n','/g\r\n')
const shim='String.prototype.matchAll=function(re){re.lastIndex=0;var a=[],m;while(m=re.exec(String(this)))a.push(m);return a};\n'
write('engine.js',shim+ts.transpile(js,{target:ts.ScriptTarget.ES5,downlevelIteration:true})+
 '\nfunction execute(payload){var p=JSON.parse(payload);return JSON.stringify(run(p.code,p.level,p.input))}')
write('NOTICE.txt','Rhino 1.7.15.1 — Mozilla Public License 2.0\nhttps://mozilla.org/MPL/2.0/\nSource: https://github.com/mozilla/rhino/tree/Rhino1_7_15_1_Release\n')
