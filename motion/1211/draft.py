from pathlib import Path
import json,os
root=Path(os.environ['LOCALAPPDATA'])/'CapCut/User Data/Projects/com.lveditor.draft/1211'
ref=Path.home()/'Downloads/1211(3).mp4'
d=json.loads((root/'draft_content.json').read_bytes())
m={a['id']:a for l in d['materials'].values() if isinstance(l,list) for a in l if 'id' in a}
tracks=[t['segments'] for t in d['tracks']]
if __name__=='__main__':
 print([(k,len(v)) for k,v in d['materials'].items() if v]);print(str(m[tracks[2][0]['material_id']])[:650]);print(str(d['materials']['texts'][0])[:1200]);
 for i,t in enumerate(tracks):
  if d['tracks'][i]['type']!='video':continue
  for s in t:
   a=m[s['material_id']];p=Path(a['path']);print(i,p.name,p.exists(),a['width'],a['height'],s['visible'],s['source_timerange']['start'],s['clip']['transform'],s['clip']['alpha'],[(k['property_type'],[(q['time_offset']//16666,q['values']) for q in k['keyframe_list']][:5]) for k in s['common_keyframes']]);
