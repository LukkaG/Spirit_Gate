// Importação e roundtrip pela API pública; mantém a proveniência da arte gerada.
const fs = require('fs');
const path = require('path');
const { createEngine } = require('C:/Users/lucas/.codex/tools/PixelHand/src/index.js');
const root = __dirname;
const engine = createEngine(path.join(root, 'PixelHand'));
function call(name, args) {
  const result = engine.call(name, args);
  if (!result.ok) throw new Error(JSON.stringify({name, violations: result.violations}));
  return result;
}
call('project_open', {root: path.join(root, 'PixelHand')});
const base = 'C:/Users/lucas/OneDrive/Desktop/REA/Spirit_Gate_VFX/Character_Animations_Base_Aprovada_v1/Base_Aprovada';
const records = [];
for (const model of ['Masculina', 'Feminina']) {
  const colors = JSON.parse(fs.readFileSync(path.join(base, model, 'idle.json'), 'utf8')).palette;
  call('palette_set', {id: model, colors});
  for (const direction of ['N','NE','E','SE','S','SW','W','NW']) {
    for (let i=0; i<8; i++) {
      const id = `${model}_${direction}_${String(i).padStart(2,'0')}`;
      const input = path.join(root, model, 'Frames', direction, `${String(i).padStart(2,'0')}.png`);
      const imported = call('import_png', {path: input, palette: model, name: id,
        provenance: {origin: 'image_gen + approved original head compositing', source: input, license: 'User-supplied base and newly generated action; artistic approval pending'}});
      const exported = call('export_indexed_png', {cel: id, name: id});
      records.push({id, input, output: exported.file, quarantined: imported.quarantined, worst_delta: imported.worst_delta});
    }
  }
  console.log(`${model}: 64 frames importados e reexportados pelo PixelHand`);
}
fs.writeFileSync(path.join(root,'PixelHand','roundtrip.json'), JSON.stringify(records,null,2));
