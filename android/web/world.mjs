export function board(l){
 const y0=l.grid.findIndex(s=>s.includes('S'))
 let y=y0,x=l.grid[y].indexOf('S'),say=''
 const key=(a,b)=>a+','+b
 const hp=Object.fromEntries(l.enemies.map(e=>[key(e.x,e.y),e.hp]))
 const gems=new Set(),doors=new Set(l.doors.map(d=>key(d.x,d.y)))
 l.grid.forEach((r,j)=>[...r].forEach((ch,i)=>{if(ch==='*')gems.add(key(i,j))}))
 const frames=[],vars={}
 function push(event,text='',extra={}){
  if(frames.length>350)throw Error('动作过多，请检查循环')
  const frame={x,y,event,text:String(text).slice(0,90),say,hp:{...hp},gems:[...gems],doors:[...doors],vars:{...vars}}
  if(extra.tx!==undefined)frame.tx=extra.tx
  if(extra.ty!==undefined)frame.ty=extra.ty
  frames.push(frame)
 }
 push('start')
 const dirs=new Map([['right',[1,0]],['left',[-1,0]],['up',[0,-1]],['down',[0,1]]])
 function action(m,[a,b]){
  if(/^move(Up|Down|Right|Left)$/.test(m)){
   const [dx,dy]=dirs.get(m.slice(4).toLowerCase()),n=a??1
   if(!Number.isInteger(n)||n<1||n>100)throw Error('步数需为 1 至 100 的整数')
   for(let i=0;i<n;i++){
    const nx=x+dx,ny=y+dy,k=key(nx,ny),s=l.grid[ny]?.[nx]
    if(!s||s==='#'||hp[k]||doors.has(k)){
     push('blocked','前方受阻',{tx:nx,ty:ny})
     throw Error('前方有墙壁、守卫或锁住的门')
    }
    x=nx;y=ny;push('move','移动至 '+x+', '+y)
   }
  }else if(m==='collectGem'){
   if(!gems.delete(key(x,y)))throw Error('脚下没有宝石')
   push('gem','收集宝石 +1',{tx:x,ty:y})
  }else if(m==='attack'){
   if(!dirs.has(a))throw Error('攻击方向无效')
   const [dx,dy]=dirs.get(a),nx=x+dx,ny=y+dy,k=key(nx,ny)
   if(!hp[k])throw Error('相邻格没有守卫')
   hp[k]--;push(hp[k]===0?'kill':'attack',hp[k]?'击中守卫':'击败守卫',{tx:nx,ty:ny})
  }else if(m==='unlockDoor'){
   const d=l.doors.find(d=>Math.abs(d.x-x)+Math.abs(d.y-y)===1&&d.code===a)
   if(!d||!doors.delete(key(d.x,d.y)))throw Error('靠近门并检查密码')
   push('unlock','已开门',{tx:d.x,ty:d.y})
  }else if(m==='say'){say=String(a).slice(0,80);push('say',say)}
  else if(m==='logVar'){vars[String(a)]=String(b);push('var',a+' = '+b)}
  else if(m==='summon'){
   const name=a&&a.fields&&typeof a.fields.get==='function'?(a.fields.get('name')||''):''
   const kind=a&&a.type?a.type:'伙伴'
   push('summon',name?kind+': '+name:kind,{tx:x,ty:y})
  }
  else throw Error('未知指令 '+m)
 }
 return {frames,action,goal:()=>l.grid[y][x]!=='G'?'还没抵达终点':gems.size?'还有宝石未收集':doors.size?'请打开所有门':Object.values(hp).some(Boolean)?'还有守卫未击败':''}
}
export function puzzle(item){
 const p=item.parsons
 if(item.id!=='arena-e3-1')return p
 return {...p,wrapperPrefix:p.wrapperPrefix+'\nint[] energy={7,15,23,31,42,56,88}; int target=42,found=-1;',
 blocks:p.blocks.map((b,i)=>i===1?{...b,display:'while (left ____ right) {int mid=left+(right-left)/2; hero.logVar("mid",mid); if(energy[mid]==target){found=target;break;} if(energy[mid]<target)left=mid+1;else right=mid-1;}'}:b)}
}