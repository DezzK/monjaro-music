#!/bin/bash
# Regenerates the chapter fixtures for ChapterReaderTest. Every file is a few
# seconds of silence at a low bitrate. Needs an ffmpeg built with libmp3lame
# and libopus; the native aac, flac and vorbis encoders cover the rest.
#
#   FFMPEG=/path/to/ffmpeg ./make-fixtures.sh
#
# The tests expect these chapters (FIXTURE_CHAPTERS in Fixtures.kt); change both together.
set -euo pipefail

FFMPEG=${FFMPEG:-ffmpeg}
cd "$(dirname "$0")"

BOOK_TITLE="Тестовая книга"
DURATION_MS=4000
# Keep the fractional seconds under .5: ffmpeg's Vorbis comment writer rounds
# the whole seconds instead of truncating them, so 3.700 comes out as 04.700.
STARTS=(0 1250 3400)
TITLES=("Глава первая" "Вторая: «ёжик»" "Third")

timestamp() {
	local ms=$1
	printf '%02d:%02d:%02d.%03d' $((ms / 3600000)) $((ms / 60000 % 60)) $((ms / 1000 % 60)) $((ms % 1000))
}

metadata=$(mktemp)
trap 'rm -f "$metadata"' EXIT
{
	echo ';FFMETADATA1'
	echo "title=$BOOK_TITLE"
	for i in "${!STARTS[@]}"; do
		printf '[CHAPTER]\nTIMEBASE=1/1000\nSTART=%d\nEND=%d\ntitle=%s\n' \
			"${STARTS[i]}" "${STARTS[i + 1]:-$DURATION_MS}" "${TITLES[i]}"
	done
} > "$metadata"

# ffmpeg writes chapters into Ogg Vorbis and FLAC only as plain comments, so
# spell them out. The last chapter's keys are lowercase on purpose.
comments=()
for i in "${!STARTS[@]}"; do
	time_key=$(printf 'CHAPTER%03d' "$i")
	name_key="${time_key}NAME"
	if [ "$i" -eq $((${#STARTS[@]} - 1)) ]; then
		time_key=$(echo "$time_key" | tr '[:upper:]' '[:lower:]')
		name_key=$(echo "$name_key" | tr '[:upper:]' '[:lower:]')
	fi
	comments+=(-metadata "$time_key=$(timestamp "${STARTS[i]}")" -metadata "$name_key=${TITLES[i]}")
done

silence() {
	local sample_rate=$1 channels=$2
	echo -f lavfi -t "$((DURATION_MS / 1000))" -i "anullsrc=r=$sample_rate:cl=$channels"
}

# The last argument is the output file. Bit-exact output (it has to follow the
# inputs to apply to the output) keeps the files identical between runs.
encode() {
	local output=${!#}
	"$FFMPEG" -hide_banner -loglevel error -y "${@:1:$#-1}" -fflags +bitexact -flags:a +bitexact "$output"
}

with_chapters=(-i "$metadata" -map 0:a -map_metadata 1 -map_chapters 1)

# ID3v2.4 with UTF-8 titles, CTOC and CHAP frames.
encode $(silence 8000 mono) "${with_chapters[@]}" -c:a libmp3lame -b:a 8k chapters-id3v24.mp3
# ID3v2.3: UTF-16 titles with a BOM, ISO-8859-1 for the ASCII one.
encode $(silence 8000 mono) "${with_chapters[@]}" -c:a libmp3lame -b:a 8k -id3v2_version 3 chapters-id3v23.mp3
# Both a Nero chpl box and a QuickTime chapter text track.
encode $(silence 8000 mono) "${with_chapters[@]}" -c:a aac -b:a 8k chapters.m4b
# CHAPTERxxx comments in the OpusTags packet.
encode $(silence 8000 mono) "${with_chapters[@]}" -c:a libopus -b:a 6k chapters.opus
encode $(silence 8000 stereo) -metadata "title=$BOOK_TITLE" "${comments[@]}" -c:a vorbis -strict experimental chapters.ogg
encode $(silence 8000 mono) -metadata "title=$BOOK_TITLE" "${comments[@]}" -c:a flac chapters.flac
# An ID3 tag with a title and nothing else.
encode $(silence 8000 mono) -metadata "title=$BOOK_TITLE" -c:a libmp3lame -b:a 8k no-chapters.mp3
