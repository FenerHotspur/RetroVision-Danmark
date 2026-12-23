#!/bin/bash
# all.sh <out dir> : every picture in final size (about an hour on two cores). hero = 3840 px wide (4K source).
cd "$(dirname "$0")"; O=$1; mkdir -p $O; one() { [ -s $O/$2.png ] || python3 render.py $1 $O/$2.png $3 $4 ${5:-white} > $O/$2.log 2>&1; }
one room room 3840 28; for p in white:w black:b; do one hero hero_${p#*:} ${HERO:-3840} 28 ${p%:*}; done
for i in 0 1 2 3; do for p in white:w black:b; do one case$i case${i}_${p#*:} 800 40 ${p%:*}; done; done
for i in 0 1 2; do one stack$i stack$i 1140 40; one empty$i empty$i 800 32; done
for p in white:w black:b; do one tape tape_${p#*:} 2560 28 ${p%:*}; done; for p in white:w black:b; do one edge edge_${p#*:} 480 48 ${p%:*}; done; one hub hub 640 48; echo done > $O/done
