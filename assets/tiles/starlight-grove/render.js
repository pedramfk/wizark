function drawMap(c,bank,map,sheet,hero,options={}){
 const ctx=c.getContext('2d'),time=options.time||0;
 ctx.imageSmoothingEnabled=false;
 const [ground,landmarks]=bank.sheets;
 ctx.clearRect(0,0,c.width,c.height);
 for(const layer of map.layers){
  for(let n=0;n<layer.data.length;n++){
   const gid=layer.data[n];if(!gid)continue;
   let tile=ground.tiles[gid-1];
   if(tile.animation){
    const j=Math.floor(time/tile.animation[0].duration)%tile.animation.length;
    tile=ground.tiles[tile.animation[j].tileid]
   }
   ctx.drawImage(sheet,...tile.combined,n%map.width*32,Math.floor(n/map.width)*32,32,32)
  }
 }
 let list=map.scenery;
 if(options.hero&&hero)list=[...list,map.markers[0]].sort((a,b)=>a.y-b.y);
 for(let o of list){
  if(o.gid){
   ctx.drawImage(sheet,...landmarks.tiles[o.gid-landmarks.firstgid].combined,o.x-64,o.y-128,128,128)
  }else{
   const shadow=ground.tiles.find(t=>t.name==='shadow');
   ctx.drawImage(sheet,...shadow.combined,o.x-16,o.y-21,32,32);
   ctx.drawImage(hero,o.x-48,o.y-61)
  }
 }
 if(options.boxes){
  ctx.fillStyle='#ff375653';ctx.strokeStyle='#ffb3af';ctx.lineWidth=1;
  for(let [x,y,w,h] of options.boxes){ctx.fillRect(x,y,w,h);ctx.strokeRect(x+.5,y+.5,w-1,h-1)}
  for(let point of map.markers){
    let {x,y}=point;
    ctx.fillStyle='#142332';ctx.fillRect(x-9,y-9,19,19);
    ctx.fillStyle='#74ffe6';ctx.fillRect(x-6,y-1,13,3);ctx.fillRect(x-1,y-6,3,13)
   }
 }
}
if(typeof module==='object'&&module.exports)module.exports=drawMap;
