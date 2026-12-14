$ErrorActionPreference='Stop'
Set-Location "$PSScriptRoot/../.."
foreach ($id in 'EN08','RU08') {
  $temp="twenty/08/$id-master.mp4"
  .\node_modules\.bin\remotion.cmd render twenty/08/index.tsx $id $temp --concurrency=1 --bundle-cache=false --public-dir=twenty/08/sound --log=error
  if ($LASTEXITCODE) { throw 'Render failed' }
  ffmpeg -v error -y -i $temp -i "twenty/08/sound/$($id.Substring(0,2)).wav" -map 0:v -map 1:a -c:v copy -c:a aac -b:a 256k -movflags +faststart "out/$id.mp4"
  if ($LASTEXITCODE) { throw 'Mux failed' }
  Remove-Item $temp
  ffprobe -v error -show_entries format=duration:stream=codec_name,width,height,r_frame_rate,nb_frames,duration -of compact "out/$id.mp4"
  ffmpeg -loglevel error -y -i "out/$id.mp4" -vf "select='eq(mod(n,144),36)',scale=225:400,tile=5x1" -frames:v 1 "twenty/08/$id.jpg"
}
