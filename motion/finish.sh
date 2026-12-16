# Joins picture and score, makes the light copy and the review sheets.
set -e
ffmpeg -y -loglevel error -i work/film/video.mp4 -i work/film/score.wav -af "volume=-1.5dB" -c:v copy -c:a aac -b:a 320k -movflags +faststart -shortest koth-client.mp4
ffmpeg -y -loglevel error -i koth-client.mp4 -vf "hqdn3d=1:1:2:2" -c:v libx264 -preset slow -b:v 4300k -maxrate 9M -bufsize 14M -pix_fmt yuv420p -colorspace bt709 -color_primaries bt709 -color_trc bt709 -c:a aac -b:a 192k -movflags +faststart koth-client-ligero.mp4
for f in koth-client.mp4 koth-client-ligero.mp4; do ffprobe -v error -show_entries stream=codec_name,width,height,r_frame_rate,nb_frames,duration -show_entries format=size,duration -of compact $f; done
ffmpeg -y -loglevel error -ss 0.25 -i koth-client.mp4 -vf "fps=2,scale=384:-1,tile=8x12" -frames:v 1 work/film/all.png
ffmpeg -y -loglevel error -i koth-client.mp4 -vf "select='between(t,1.6,2.19)+between(t,11.7,12.29)+between(t,14.6,15.19)+between(t,17.8,18.39)+between(t,21.7,22.29)+between(t,27.8,28.39)+between(t,29.8,30.39)+between(t,35.8,36.39)+between(t,41.8,42.39)+between(t,43.8,44.39)',select='not(mod(n,6))',scale=384:-1,tile=6x10" -fps_mode vfr -frames:v 1 work/film/cuts.png
