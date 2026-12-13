import {bundle} from '@remotion/bundler';
import {getCompositions, openBrowser, renderStill} from '@remotion/renderer';
import {mkdir, mkdtemp, rm, symlink} from 'node:fs/promises';
import {resolve} from 'node:path';

// Render a contact sheet's worth of frames without copying both sets of plates.
await mkdir('out/review', {recursive:true});
const root = await mkdtemp(resolve('out','preview-'));
const print = process.argv[2]==='--2d';
const args=process.argv.slice(print?3:2);
const frames = args.length ? args.map(Number) : print ?
  [8,42,61,75,98,144,187,226,263,308,352,437,497,570,614,681,745,806,887,962,1018,1125] :
  [18,58,96,111,129,157,205,253,339,428,466,548,714,812,942,1021,1088,1156];
const serveUrl = await bundle({entryPoint:resolve(print?'src/print/index.tsx':'src/index.ts'), publicDir:resolve(root,'empty'), outDir:root});
await symlink(resolve(print?'public2d':'public'),resolve(root,'public'),'junction');
const puppeteerInstance = await openBrowser('chrome');
try {
  for(const composition of await getCompositions(serveUrl,{puppeteerInstance})) {
    for (const frame of frames) {
      const output = resolve('out/review',`${composition.id}-${frame}.jpg`);
      await renderStill({composition,serveUrl,frame,puppeteerInstance,scale:.5,output,imageFormat:'jpeg',jpegQuality:92,overwrite:true});
    }
    console.log(`Saved ${frames.length} frames from ${composition.id} to out/review/`);
  }
} finally {
  await puppeteerInstance.close({silent:true});
  await rm(root,{recursive:true,force:true});
}
