# sh sheet.sh name t1 t2 ... : contact sheet, 2 columns
n=$1; shift; i=0; a=""; l=""; c=""
for t in "$@"; do a="$a -i work/film/t-$t.png"; c="$c[$i]scale=960:540[a$i];"; l="$l$([ $i -gt 0 ] && echo '|')$((i%2*960))_$((i/2*540))"; i=$((i+1)); done
m=""; for k in $(seq 0 $((i-1))); do m="$m[a$k]"; done
ffmpeg -y -loglevel error $a -filter_complex "$c${m}xstack=inputs=$i:layout=$l:fill=black" work/film/$n.png
