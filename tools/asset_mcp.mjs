import {Client} from '../../.mcp-tools/blockbench-mcp/node_modules/@modelcontextprotocol/sdk/dist/esm/client/index.js';
import {StdioClientTransport} from '../../.mcp-tools/blockbench-mcp/node_modules/@modelcontextprotocol/sdk/dist/esm/client/stdio.js';
import fs from 'node:fs/promises';
const root = 'D:/mcmods/Archessential_Craft';
const server = process.argv[2];
const client = new Client({name:'archessential-assets',version:'1.0.0'});
const transport = new StdioClientTransport(server === 'blockbench'
  ? {command:'node',args:[root+'/.mcp-tools/blockbench-mcp/dist/index.js'],stderr:'pipe'}
  : {command:root+'/.mcp-tools/aseprite-mcp/.venv/Scripts/python.exe',args:['-m','aseprite_mcp'],
     env:{...process.env,ASEPRITE_PATH:'D:/BigDate/Softerware/aseprite-v1.3.18.6/aseprite.exe',ASEPRITE_MCP_WORKSPACE:root+'/art',PYTHONPATH:root+'/.mcp-tools/aseprite-mcp/src'},stderr:'pipe'});
await client.connect(transport);
try {
 if (process.argv[3] === 'list') {
  const result=await client.listTools();
  await fs.writeFile(root+'/art/'+server+'-tools.json',JSON.stringify(result,null,2));
  console.log(result.tools.map(t=>({name:t.name,description:t.description.slice(0,110)})));
 } else {
  const calls=JSON.parse(await fs.readFile(process.argv[3],'utf8'));
  for (const call of calls) {
   const result=await client.callTool({name:call.name,arguments:call.arguments??{}},undefined,{timeout:180000});
   if(call.output) await fs.writeFile(call.output,JSON.stringify(result,null,2));
   console.log(JSON.stringify({name:call.name,result:result.content.filter(c=>c.type==='text')}));
   if(result.isError) throw new Error('MCP call failed');
  }
 }
} finally {await client.close();}
