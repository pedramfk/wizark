(function(root,factory){
 if(typeof module==='object'&&module.exports)module.exports=factory();else root.Grove=factory();
})(this,function(){
'use strict';
const dirs=[[0,-1],[1,0],[0,1],[-1,0],[1,-1],[1,1],[-1,1],[-1,-1]];
function random(n){
 let i=n|0;
 return function(a,b){i=i+0x6d2b79f5|0;let t=i;t=Math.imul(t^t>>>15,t|1);t^=t+Math.imul(t^t>>>7,t|61);let q=((t^t>>>14)>>>0)/4294967296;return b===undefined?a===undefined?q:Math.floor(q*a):a+Math.floor(q*(b-a+1))};
}
function generate(bank,seed=42,theme='grove'){
 const {floor:F,round:R,abs:A,max:X,min:M,sin,cos}=Math;
 const rng=random(seed),pick=a=>a[rng(a.length)];
 const small=bank.sheets[0].tiles,large=bank.sheets[1].tiles,ids={},objects={};
 for(let o of small)ids[o.name]=o.id+1;
 for(let o of large)objects[o.name]=o;
 const W=38,H=26,N=W*H,range=(x,y)=>x>=0&&y>=0&&x<W&&y<H;
 const cell=(x,y)=>y*W+x,layer=name=>({name,data:new Array(N).fill(0)});
 let layers=['Ground','Shade','Banks','Water','Paths','Foundations','Bridges','Details','Walls','Props','Effects'].map(layer);
 let [base,foliage,cliffs,stream,trail,paving,bridge,decor,wall,item,fx]=layers.map(o=>o.data);
 let scenery=[],markers=[],reserved=new Set();
 const marker=(name,x,y)=>{markers.push({name,x:R(x*32),y:R(y*32)});reserved.add(cell(F(x),F(y)))};
 function drop(name,x,y){
  let o=objects[name];if(!o)throw Error('Missing scenery '+name);
  scenery.push({name,gid:481+o.id,x:R(x*32),y:R(y*32),width:128,height:128})
 }
 const put=(a,x,y,gid)=>{if(range(x,y)){if(typeof gid==='string')gid=ids[gid];if(!gid)throw Error('Invalid tile');a[cell(x,y)]=gid}};
 const prop=(x,y,key)=>put(item,x,y,key),detail=(x,y,key)=>put(decor,x,y,key),effect=(x,y,key)=>put(fx,x,y,key);
 const set=()=>new Uint8Array(N);
 const rect=(arr,x,y,w,h,v=1)=>{for(let j=y;j<y+h;j++)for(let i=x;i<x+w;i++)if(range(i,j))arr[cell(i,j)]=v};
 function route(arr,n,points){
  let [x,y]=points[0];rect(arr,x,y,n,n);
  for(let j=1;j<points.length;j++){
    let [a,b]=points[j];while(x!==a||y!==b){if(a!==x)x+=Math.sign(a-x);else y+=Math.sign(b-y);rect(arr,x,y,n,n)}
  }
 }
 function paint(a,arr,name,pad=false){
   let lut=bank.lookup[name];
   for(let j=0;j<H;j++)for(let i=0;i<W;i++){
     let z=cell(i,j);if(!arr[z])continue;
     let mask=0;for(let k=0;k<(lut.length===16?4:8);k++){let x=i+dirs[k][0],y=j+dirs[k][1];if(range(x,y)?arr[cell(x,y)]:pad)mask|=1<<k}
     let choice=lut[mask]+1;
     if(mask===255){
      if(name==='cliff')choice=ids['meadow_'+pick([0,0,1,1,3])];
      else if(name==='water'||name==='grove'||name==='cobble'||name==='trail'||name==='lava')choice=ids[name+'_'+pick(name==='grove'?[0,1,1,3]:[0,0,0,1,1,2,3])]
     }
     a[z]=choice
   }
 }
 function ell(a,x,y,w,h){for(let j=0;j<H;j++)for(let i=0;i<W;i++)if(((i-x)/w)**2+((j-y)/h)**2<=1)a[cell(i,j)]=1}
 if(theme==='grove'){
  const d=seed===42?0:rng(-1,1),c=18+d,b=seed===42?12:rng(11,14);
  let lake=set(),lanes=set(),high=set(),court=set(),shade=set(),rail=set(),stone=set(),bush=set();
  for(let i=0;i<N;i++)base[i]=ids['meadow_'+pick([0,0,0,0,1,1,1,3,3,3,3,2])];
  // Water narrows at the bridge. Both banks wander independently.
  const bend=pick([-1,1]),off=rng(0,6);
  for(let j=0;j<H;j++){
   let up=j-b,ex=A(up)<3?0:R((.5+.85*sin(.51*j+off))*(up<0?-bend:bend));
   let w=A(up)<=2?4:A(up)<6?5:6;
   let start=c-1+ex-F((w-4)/2);if(j>3){start=X(15,M(22-w,start))}
   if(j<=2){start=c-1;w=4}else if(j===3){start=c-2;w=6}
   rect(lake,start,j,w,1);
   if(j<3||j>22)rect(shade,start-1,j,w+2,1)
  }
  for(let x=0;x<W;x++){
   let q=R(2.4+.8*sin(x*.59)+.47*cos(x+3.1*off));
   if(A(x-c-.5)<5)q=3;for(let i=0;i<q;i++)if(!lake[cell(x,i)])high[cell(x,i)]=1
  }
  for(let [x,y,rx,ry] of [[3,4,5,4],[12,3,4,2],[0,12,3,8],[6,23,4,3],[1,23,6,6],[14,21,2.1,3],[23,4,2.3,4],[33,2,8,2.2],[36,9,2,6],[35,17,3,3],[33,22,6,4],[23,25,5,3]])ell(shade,x,y,rx,ry);
  // A fork on both sides of the river connects all the principal landmarks.
  const left=seed===42?9:rng(8,10),right=seed===42?26:rng(26,28),start=seed===42?10:rng(8,12);
  route(lanes,2,[[start,H-1],[start,20],[left,20],[left,b],[right,b]]);
  route(lanes,2,[[left,b],[left,10],[6,10],[6,7]]);
  route(lanes,2,[[left,10],[left,9],[11,9],[11,6]]);
  route(lanes,2,[[left,16],[6,16],[6,15]]);
  route(lanes,2,[[right,b],[right,9],[28,9],[28,7]]);
  route(lanes,2,[[right,b],[right,15],[30,15],[30,17],[33,17],[33,16]]);
  route(lanes,1,[[27,16],[27,19],[25,19],[25,21]]);
  rect(court,25,6,7,5);rect(court,27,5,3,1);rect(court,26,11,5,1);
  rect(court,5,7,4,2);rect(court,10,6,4,2);
  rect(court,32,16,4,2);
  for(let z=0;z<N;z++){if(lake[z]){high[z]=0;shade[z]=0;lanes[z]=0}if(court[z])lanes[z]=1}
  paint(foliage,shade,'grove',true);paint(cliffs,high,'cliff',true);paint(stream,lake,'water',true);paint(trail,lanes,'trail',true);paint(paving,court,'cobble');
  for(let j=b;j<b+2;j++)for(let i=c-2;i<=c+3;i++){
    put(bridge,i,j,j===b?'bridge_ew_north':'bridge_ew_south');stream[cell(i,j)]=0
  }
  for(let j=0;j<H;j++)for(let i=0;i<W;i++){
   let z=cell(i,j);
   if(stream[z]&&rng()<.28){
    if(!lake[z-1]||!lake[z+1]){if(j>3&&i%3===1)detail(i,j,pick(['lotus','lily_pad','reeds']))}
    else effect(i,j,'ripples_0')
   }
   if(!lanes[z]&&!court[z]&&!lake[z]&&!high[z]&&rng()<.23){
    let grass=shade[z]?['forest_shrub','forest_tufts','forest_tufts','fern','violet_caps','grass']:['tufts','tufts','grass','daisies','buttercups','poppies','red_caps','violets','pebbles','wildflowers'];
    detail(i,j,pick(grass))
   }
   if(!court[z]&&lanes[z]&&rng()<.075)detail(i,j,pick(['pebbles','chips','fallen_leaves']));
  }
  // The hero view is a clearing between the town and the waygate.
  marker('spawn',c-3.1,b+1.23);marker('waygate',28.5,8.48);marker('exit',33.53,17.42);marker('trailhead',start+.75,25.4);
  for(let x=0;x<38;x+=1.69+rng()*.88)if(A(x-c-.5)>4.4)drop(pick(['sun_oak','blue_fir','blue_fir','sun_oak']),x+.7,rng(13,27)/10);
  for(let x of [.3,2.2,4.35,7.2,9.3,13.4,22.7,25,30.1,33.5,36.8]){
    if(A(x-c)<4.4)continue;
    drop(pick(['blue_fir','blue_fir','sun_oak','star_blossom']),x,rng(34,44)/10)
  }
  for(let x of [.2,37.9])for(let y=5;y<27;y+=1.4+rng()*1.45)drop(pick(['blue_fir','blue_fir','sun_oak','sun_oak']),x+(x<1?1:-1)*rng()*.7,y+rng()*.8);
  for(let x=.25;x<38;x+=1.8+rng()*.75)if(A(x-start-.7)>2.6&&A(x-c-.3)>4.6)drop(pick(['sun_oak','blue_fir','star_blossom']),x,25.7+rng()*.95);
  for(let [key,x,y] of [
   ['star_blossom',3.3,7.2],['cottage',6.85,7.95],['spire',12.15,6.65],['sun_oak',14.1,8.3],['blue_fir',2.2,11],['blue_fir',3.8,13.1],
   ['bazaar',5.7,15.9],['well',12.9,17.6],['fairy_cap',4.2,18.3],['sun_oak',2.55,20.5],['blue_fir',4.6,22.3],['star_blossom',6.45,23.05],['moss_rocks',3.65,23.9],['moss_rocks',13.65,20.6],['blue_fir',14.2,23.8],
   ['blue_fir',23.3,6.64],['star_blossom',24.95,6.18],['waygate',28.5,7.94],['star_blossom',32.32,6.27],['blue_fir',34.95,7.1],
   ['sentinel',25,9.08],['sentinel',32,9.08],['moon_crystal',23.46,10.19],['moon_crystal',33.8,9.92],
   ['sun_oak',35.7,11.76],['rune_stone',30.62,13.58],['withered_oak',32.42,14],['grotto',33.53,16.9],['moss_rocks',36.1,17.8],
   ['ruined_pillar',29.25,18.1],['ruined_pillar',32.28,19.65],['camp_tent',24.7,20.33],['blue_fir',22.94,19.53],['moss_rocks',26.95,23.14],
   ['blue_fir',34.7,22.57],['sun_oak',30.4,22.5],['blue_fir',32.37,23.95],['fairy_cap',28.6,21.8]
  ])drop(key,x,y);
  route(rail,1,[[3,9],[5,9]]);route(rail,1,[[12,9],[14,9]]);route(rail,1,[[5,18],[7,18],[7,19]]);
  route(rail,1,[[11+X(0,left-9),18],[13,18]]);
  route(stone,1,[[24,7],[24,8]]);route(stone,1,[[32,7],[32,8]]);
  route(stone,1,[[29,19],[30,19]]);route(stone,1,[[34,19],[35,19],[35,18]]);
  route(bush,1,[[3,11],[5,11]]);route(bush,1,[[3,16],[3,17]]);
  for(let e of [rail,stone,bush])for(let z=0;z<N;z++)if(lanes[z]||court[z]||lake[z])e[z]=0;
  paint(wall,rail,'fence');paint(wall,stone,'wall');paint(wall,bush,'hedge');
  for(let [x,y,key] of [
   [4,8,'barrel'],[8,8,'crate'],[9,7,'berries'],[13,10,'stump'],[3,15,'crate'],[4,16,'barrel'],[5,16,'gold_sack'],[7,15,'sign_east'],[5,17,'health'],
   [12,b-1,'sign_east'],[12,b+2,'berries'],[15,20,'red_caps'],[23,9,'violets'],[25,10,'brazier'],[31,10,'brazier'],[28,9,'warp'],
   [32,11,'thorns'],[33,12,'headstone'],[35,14,'column'],[31,16,'brazier'],[35,16,'brazier'],[34,18,'chest'],[30,18,'key'],
   [26,16,'sign_west'],[23,20,'log'],[24,21,'fire'],[26,21,'stump'],[24,22,'log'],[22,18,'red_caps'],[28,22,'berries'],[27,20,'cauldron'],[22,15,'berries'],[34,20,'thorns']
  ]){
   if(range(x,y)&&ids[key]&&!lake[cell(x,y)]&&!bridge[cell(x,y)]&&!reserved.has(cell(x,y))&&!(lanes[cell(x,y)]&&['stump','berries','red_caps'].includes(key)))prop(x,y,key)
  }
  for(let i=0;i<3;i++)prop(c-7+i,b,'coin')
  for(let j of [0,1,2])for(let x=c-1;x<=c+2;x++)effect(x,j,'waterfall_0');
  for(let x=c-1;x<=c+2;x++)effect(x,3,'splash_0');
  for(let j=4;j<H;j++){
   let l=lake.slice(j*W,(j+1)*W).indexOf(1),r=lake.slice(j*W,(j+1)*W).lastIndexOf(1);
   if(A(j-b)<=2)continue;
   if(j%5===0)detail(l,j,pick(['lotus','lily_pad','reeds']));
   if(j%6===1)detail(r,j,pick(['lotus','lily_pad','reeds']));
   for(let x of [l-1,r+1])if(!wall[cell(x,j)]&&!lanes[cell(x,j)]&&rng()<.74)detail(x,j,pick(['grass','fern','daisies','violets','grass']));
  }
  drop('moss_rocks',c-1.74,2.95);drop('moss_rocks',c+3.89,2.87);effect(28,6,'wisp_0');effect(23,9,'wisp_0');effect(30,12,'wisp_0');effect(33,8,'wisp_0');
 }else{
   crypt()
 }
 scenery.sort((a,b)=>a.y-b.y);
 return {width:W,height:H,tilewidth:32,tileheight:32,theme,seed,layers,scenery,markers};
 function crypt(){
   let lava=set(),walls=set(),court=set(),dock=set();
   const c=rng(17,19),b=rng(11,13),l=rng(9,11),r=rng(26,28),L=rng(2,5),R0=rng(2,5),V=rng(20,23),Z=rng(20,23);
   const upper=b-3,lower=b+4;
   for(let z=0;z<N;z++)base[z]=ids['basalt_'+pick([0,0,0,0,1,1,2,3])];
   // Carve four halls, a central island and a cross-shaped crossing.
   function chamber(x,y,xx,yy){
    rect(walls,x,y,xx-x+1,yy-y+1);rect(walls,x+1,y+1,xx-x-1,yy-y-1,0)
   }
   rect(lava,l+1,0,r-l-1,H);
   rect(lava,c-5,0,12,upper+1,0);rect(lava,c-5,lower,12,H-lower,0);
   rect(lava,c-3,b-2,8,6,0);
   for(let y=0;y<L;y++)rect(lava,0,y,l+(y===0?2:rng(-3,0)),1);
   for(let y=0;y<R0;y++)rect(lava,r+rng(1,4),y,W-r,1);
   for(let y=V+1;y<H;y++)rect(lava,0,y,l+rng(-3,1),1);
   for(let y=Z+1;y<H;y++)rect(lava,r+rng(0,3),y,W-r,1);
   chamber(0,L,l,V);chamber(r,R0,W-1,Z);
   chamber(c-5,0,c+6,upper);chamber(c-5,lower,c+6,H-1);
   rect(walls,l,b,1,2,0);rect(walls,r,b,1,2,0);
   rect(walls,c,upper,2,1,0);rect(walls,c,lower,2,1,0);rect(walls,c,H-1,2,1,0);
   rect(court,c-3,3,8,4);rect(court,c-1,7,4,upper-7);
   rect(court,c-2,b-1,6,4);rect(court,c-1,lower+1,4,H-lower-2);
   rect(court,3,b-2,l-4,6);rect(court,r+2,b-2,33-r,6);
   for(let j=b;j<b+2;j++)for(let i=l;i<=r;i++){
    if(i<c-3||i>=c+5){
     put(bridge,i,j,j===b?'bridge_ew_north':'bridge_ew_south');dock[cell(i,j)]=1
    }
   }
   for(let z=0;z<N;z++)if(dock[z])lava[z]=0;
   paint(stream,lava,'lava',true);paint(paving,court,'cobble');paint(wall,walls,'wall');
   for(let i=1;i<l;i++)put(wall,i,L,i===2||i===l-2?'wall_window':i===5?'wall_banner':'wall_face');
   for(let i=r+1;i<W-1;i++)put(wall,i,R0,i===r+2||i===W-3?'wall_window':i===33?'wall_banner':'wall_face');
   for(let i=c-4;i<c+6;i++){
      put(wall,i,0,'wall_face');
      if(i!==c&&i!==c+1)put(wall,i,lower,i===c-3||i===c+4?'wall_banner':'wall_face')
   }
   for(let i of [c,c+1]){put(bridge,i,upper,'steps_n');put(bridge,i,lower,'steps_n');put(bridge,i,H-1,'steps_n')}
   for(let i of [c-4,c+5]){
    put(wall,i,0,'wall_window');drop('sentinel',i+.5,5.2);
    drop('ruined_pillar',i+.5,upper-.25);drop('sentinel',i+.5,lower+4.3);
    drop('ruined_pillar',i+.5,H-1.6)
   }
   for(let j=0;j<H;j++)for(let i=0;i<W;i++){
     let z=cell(i,j);
     if(lava[z]){if(rng()<.13)effect(i,j,'bubbles_0');continue}
     if(!wall[z]&&!bridge[z]&&rng()<.1)detail(i,j,pick(['pebbles','chips','rubble','pebbles']))
   }
   for(let x of [2,l-2,r+2,W-3]){
     let near=x<l;
     drop('ruined_pillar',x+.5,(near?L:R0)+3.3);
     drop('ruined_pillar',x+.5,(near?V:Z)-.3);
     prop(x,b-3,'brazier');prop(x,b+3,'brazier')
   }
   for(let x of [c-2,c+3]){
     prop(x,5,'brazier');prop(x,b-1,'brazier');prop(x,b+2,'brazier');prop(x,lower+3,'brazier');prop(x,23,'brazier')
   }
   for(let [x,y,t] of [
      [c,b,'warp'],[c+1,b+1,'checkpoint'],[4,b,'plate'],[5,b-1,'chest'],[6,b,'coin'],[4,b-1,'gold_sack'],
      [2,V-2,'crate'],[3,V-2,'barrel'],[1,L+4,'headstone'],[4,L+2,'column'],[6,L+2,'thorns'],[5,V-3,'key'],[6,V-3,'coin'],
      [31,b,'grimoire'],[32,b,'mana'],[34,b+1,'cauldron'],[31,b+2,'plate'],[33,Z-2,'barrel'],[34,Z-2,'crate'],[35,Z-2,'anvil'],
      [c-3,lower+5,'barrel'],[c-3,lower+6,'crate'],[c+4,lower+5,'cauldron'],[c+4,lower+6,'mana'],
      [c-1,H-3,'health'],[c+2,H-3,'coin'],[c,6,'checkpoint']])prop(x,y,t);
   for(let x of [5,6,31,32]){
     for(let y of [b-3,b+4])if(!wall[cell(x,y)])prop(x,y,pick(['spikes','pit','grate']))
   }
   drop('waygate',c+1,5.4);effect(c,4,'wisp_0');effect(c+1,4,'wisp_0');
   drop('moon_crystal',5.7,L+4.1);drop('grotto',32,R0+4.35);drop('moon_crystal',34.2,Z-3);
   marker('spawn',c+.6,22.2);marker('waygate',c+1,6.6);marker('vault',5.65,b+1.1);marker('archive',32,b+1.3);
 }

}
function collisionBoxes(level,bank){
 const boxes=[],small=bank.sheets[0].tiles,big=bank.sheets[1].tiles;
 for(const layer of level.layers){
  layer.data.forEach((gid,n)=>{
    if(!gid)return;
    const def=small[gid-1];
    let x=(n%level.width)*32,y=Math.floor(n/level.width)*32;
    for(const [u,v,w,h] of def.bounds)boxes.push([u+x,v+y,w,h,def.name]);
  })
 }
 for(let o of level.scenery){
  const def=big[o.gid-481];
  for(let [u,v,w,h] of def.bounds)boxes.push([o.x+u-64,o.y+v-128,w,h,o.name])
 }
 return boxes;
}
function routes(level,bank){
 // Test a 12 by 8 px footprint on a 4 px grid. Keep the wizard's pivot at foot level.
 const W=level.width*8,H=level.height*8,solid=new Uint8Array(W*H),dist=new Int32Array(W*H).fill(-1),q=new Int32Array(W*H);
 for(const [x,y,w,h] of collisionBoxes(level,bank)){
  let left=Math.max(0,Math.floor((x-8)/4)+1),right=Math.min(W,Math.ceil((x+w+4)/4));
  let top=Math.max(0,Math.floor((y-6)/4)+1),bottom=Math.min(H,Math.ceil((y+h+2)/4));
  for(let j=top;j<bottom;j++)solid.fill(1,j*W+left,j*W+right)
 }
 const idx=o=>Math.floor(o.y/4)*W+Math.floor(o.x/4);
 const start=idx(level.markers[0]);
 let n=0;if(!solid[start]){q[n++]=start;dist[start]=0}
 for(let i=0;i<n;i++){
   let z=q[i],x=z%W;
   for(let d of [1,-1,W,-W]){
    let v=z+d;
    if(v<0||v>=solid.length||d===1&&x===W-1||d===-1&&x===0||solid[v]||dist[v]>=0)continue;
    q[n++]=v;dist[v]=dist[z]+1
   }
 }
 return Object.fromEntries(level.markers.map(o=>[o.name,dist[idx(o)]*4]))
}
function tmx(m){
 let object=1,layer=1;
 let layers=m.layers.filter(l=>l.data.some(x=>x)).map(l=>{
   let rows=[];
   for(let y=0;y<m.height;y++)rows.push(l.data.slice(m.width*y,m.width*(y+1)).join(','));
   return ' <layer id="'+(layer++)+'" name="'+l.name+'" width="'+m.width+'" height="'+m.height+'">\n  <data encoding="csv">\n'+rows.join(',\n')+'\n  </data>\n </layer>';
 });
 const scenery=m.scenery.map(o=>'  <object id="'+(object++)+'" name="'+o.name+'" gid="'+o.gid+'" x="'+o.x+'" y="'+o.y+'" width="'+o.width+'" height="'+o.height+'"/>');
 layers.push(' <objectgroup id="'+(layer++)+'" name="Landmarks" draworder="topdown">\n'+scenery.join('\n')+'\n </objectgroup>');
 const points=m.markers.map(o=>'  <object id="'+(object++)+'" type="marker" name="'+o.name+'" x="'+o.x+'" y="'+o.y+'"><point/></object>');
 layers.push(' <objectgroup id="'+(layer++)+'" name="Gameplay markers" visible="0">\n'+points.join('\n')+'\n </objectgroup>');
 return '<?xml version="1.0" encoding="UTF-8"?>\n<map version="1.10" orientation="orthogonal" renderorder="right-down" width="'+m.width+'" height="'+m.height+'" tilewidth="32" tileheight="32" infinite="0" nextlayerid="'+layer+'" nextobjectid="'+object+'">\n <properties><property name="seed" value="'+m.seed+'"/><property name="theme" value="'+m.theme+'"/></properties>\n <tileset firstgid="1" source="terrain.tsx"/>\n <tileset firstgid="481" source="landmarks.tsx"/>\n'+layers.join('\n')+'\n</map>\n'
}
return {generate,tmx,collisionBoxes,routes};
});
