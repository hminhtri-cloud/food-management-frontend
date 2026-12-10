// Dedicated accounts/data for Android integration; never reuse a personal account.
const fs=require('node:fs/promises');
const path=require('node:path');
const {randomUUID}=require('node:crypto');
const {fork}=require('node:child_process');
const root=path.resolve(__dirname,'..'),state=path.join(root,'.emulator/backend.json');
const backendRoot=path.resolve(root,'../food-management-backend');
const backendRequire=require('node:module').createRequire(path.join(backendRoot,'package.json'));
async function serve(){
 backendRequire('dotenv').config({path:path.join(backendRoot,'.env'),quiet:true});
 const pool=backendRequire('./src/config/database'),bcrypt=backendRequire('bcrypt');
 const userApp=backendRequire('./server'),adminApp=backendRequire('./admin-server');
 const prefix=`fe-${randomUUID()}`,password=randomUUID(),users=[],ingredients=[],servers=[];
 let region,category,recipe;
 const cleanup=async()=>{for(const server of servers)await new Promise(resolve=>server.close(resolve));
  const images=(await pool.query('SELECT filename FROM media_assets WHERE user_id=ANY($1::int[])',[users])).rows;
  await pool.query('DELETE FROM users WHERE id=ANY($1::int[])',[users]);await pool.query('DELETE FROM recipes WHERE slug LIKE $1',[`${prefix}%`]);
  await pool.query('DELETE FROM ingredients WHERE id=ANY($1::int[]) OR name LIKE $2',[ingredients,`${prefix}%`]);if(region)await pool.query('DELETE FROM regions WHERE id=$1 OR name LIKE $2',[region,`${prefix}%`]);if(category)await pool.query('DELETE FROM ingredient_categories WHERE id=$1 OR name LIKE $2',[category,`${prefix}%`]);
  const dir=backendRequire('./src/modules/media/mediaService').directory;for(const image of images)await fs.unlink(path.join(dir,image.filename)).catch(()=>{});
  await pool.end();};
 try{
  const hash=await bcrypt.hash(password,4);
  for(const role of ['USER','ADMIN'])users.push((await pool.query("INSERT INTO users(email,password_hash,full_name,role) VALUES($1,$2,'Frontend E2E',$3) RETURNING id",[`${prefix}-${role}@example.com`,hash,role])).rows[0].id);
  category=(await pool.query('INSERT INTO ingredient_categories(name) VALUES($1) RETURNING id',[prefix])).rows[0].id;
  region=(await pool.query('INSERT INTO regions(name) VALUES($1) RETURNING id',[prefix])).rows[0].id;
  const ingredientName=`Ức gà kiểm thử ${prefix.slice(-8)}`;
  ingredients.push((await pool.query("INSERT INTO ingredients(name,category_id,default_unit) VALUES($1,$2,'g') RETURNING id",[ingredientName,category])).rows[0].id);
  recipe=(await pool.query("INSERT INTO recipes(slug,name,region_id,source_url) VALUES($1,$2,$3,'https://example.com/guide') RETURNING id",[prefix,`Gà áp chảo kiểm thử ${prefix.slice(-8)}`,region])).rows[0].id;
   await pool.query("INSERT INTO recipe_ingredients VALUES($1,$2,500,'g')",[recipe,ingredients[0]]);
   const plannerRecipeNames=['Mặn A','Mặn B','Canh','Tráng miệng'].map(name=>`${name} kiểm thử ${prefix.slice(-8)}`);
   for(const [index,type] of ['SAVORY','SAVORY','SOUP','DESSERT'].entries()){
    const dish=(await pool.query("INSERT INTO recipes(slug,name,region_id,dish_type,source_url) VALUES($1,$2,$3,$4,'https://example.com/guide') RETURNING id",[`${prefix}-planner-${index}`,plannerRecipeNames[index],region,type])).rows[0].id;
    await pool.query("INSERT INTO recipe_ingredients VALUES($1,$2,10,'g')",[dish,ingredients[0]]);
   }
   const internationalRecipeName=`Món quốc tế kiểm thử ${prefix.slice(-8)}`;
   const internationalRecipe=(await pool.query("INSERT INTO recipes(slug,name,region_id,cuisine,dish_type,source_url) VALUES($1,$2,$3,'INTERNATIONAL','SAVORY','https://example.com/guide') RETURNING id",[prefix+'-international',internationalRecipeName,region])).rows[0].id;
   await pool.query("INSERT INTO recipe_ingredients(recipe_id,ingredient_id,quantity,unit) VALUES($1,$2,10,'g')",[internationalRecipe,ingredients[0]]);
   const sourceRecipeName=`Món Việt theo nguồn kiểm thử ${prefix.slice(-8)}`;
   const sourceRecipe=(await pool.query("INSERT INTO recipes(slug,name,region_id,cuisine,dish_type,source_url) VALUES($1,$2,$3,'VIETNAMESE','SAVORY','https://example.com/guide') RETURNING id",[prefix+'-source',sourceRecipeName,region])).rows[0].id;
   ingredients.push((await pool.query("INSERT INTO ingredients(name,category_id,default_unit) VALUES($1,$2,'g') RETURNING id",[prefix+'-pepper',category])).rows[0].id);
   await pool.query("INSERT INTO recipe_ingredients(recipe_id,ingredient_id,quantity,unit,measure_text) VALUES($1,$2,10,'g',NULL),($1,$3,NULL,'g','Tiêu đen nêm theo khẩu vị')",[sourceRecipe,ingredients[0],ingredients[1]]);
  for(const app of[userApp,adminApp]){const server=app.listen(0,'127.0.0.1');await new Promise(resolve=>server.once('listening',resolve));servers.push(server);}
  const data={kind:'bep-nha-e2e',pid:process.pid,namespace:prefix,identifier:`${prefix}-USER@example.com`,adminIdentifier:`${prefix}-ADMIN@example.com`,password,ingredientId:ingredients[0],ingredientName,recipeId:recipe,recipeName:`Gà áp chảo kiểm thử ${prefix.slice(-8)}`,userUrl:`http://10.0.2.2:${servers[0].address().port}/`,adminUrl:`http://10.0.2.2:${servers[1].address().port}/`};
   data.plannerRecipeNames=plannerRecipeNames;
   Object.assign(data,{internationalRecipe,internationalRecipeName,sourceRecipe,sourceRecipeName});
   await fs.mkdir(path.dirname(state),{recursive:true});await fs.writeFile(state,JSON.stringify(data),{mode:0o600});
  process.send?.({ready:true});let closing=false;
  for(const signal of['SIGTERM','SIGINT'])process.once(signal,async()=>{if(closing)return;closing=true;await cleanup();await fs.unlink(state).catch(()=>{});process.exit(0);});
 }catch(error){process.send?.({error:error.message});await cleanup().catch(()=>{});process.exitCode=1;}
}
(async()=>{
 if(process.argv.includes('--serve'))return serve();
 if(process.argv.includes('--stop')){try{const data=JSON.parse(await fs.readFile(state,'utf8'));if(data.kind==='bep-nha-e2e')process.kill(data.pid,'SIGTERM');}catch(error){if(!['ENOENT','ESRCH'].includes(error.code))throw error;}return;}
 await fs.mkdir(path.dirname(state),{recursive:true});const log=await fs.open(path.join(root,'.emulator/backend.log'),'w');
 const child=fork(__filename,['--serve'],{detached:true,stdio:['ignore',log.fd,log.fd,'ipc']});
 await new Promise((resolve,reject)=>{child.once('message',message=>message.ready?resolve():reject(new Error(message.error)));child.once('error',reject);child.once('exit',code=>{if(code)reject(new Error('Backend fixture failed; inspect .emulator/backend.log'));});});
 child.disconnect();child.unref();await log.close();console.log('Isolated backend fixture ready');
})().catch(error=>{console.error(error.message);process.exitCode=1;});
