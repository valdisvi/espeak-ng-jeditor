/*
 * spectseq_synth.c
 *
 * Synthesises an edited SpectSeq directly from its peaks, instead of asking
 * espeak-ng to look the phoneme up by name.  This is the in-process equivalent
 * of espeakedit's SpectSeq::MakeWave() / SpectFrame::MakeWaveF().
 *
 * espeak-ng does not export its wave generator, so this file is linked with a
 * hidden-visibility copy of espeak-ng's wavegen.c (see updateJNIchanges.sh).
 * The copy is driven through its normal command queue, which keeps the
 * waveform identical to normal espeak-ng synthesis without patching the
 * installed libespeak-ng.
 */

#define _GNU_SOURCE

#include <stdint.h>
#include <stdlib.h>
#include <string.h>

#include "config.h"

#include "src/libespeak-ng/voice.h"
#include "src/libespeak-ng/synthesize.h"
#include "src/libespeak-ng/wavegen.h"
#include "src/libespeak-ng/spect.h"

#include "spectseq_synth.h"

/*
 * ---------------------------------------------------------------------------
 * Symbols normally provided by other espeak-ng translation units.  They are
 * kept local to libespeakservice.so because the build compiles this file with
 * -fvisibility=hidden.
 * ---------------------------------------------------------------------------
 */

voice_t *voice;

const unsigned char env_fall[128] = {
	0xff, 0xfd, 0xfa, 0xf8, 0xf6, 0xf4, 0xf2, 0xf0,
	0xee, 0xec, 0xea, 0xe8, 0xe6, 0xe4, 0xe2, 0xe0,
	0xde, 0xdc, 0xda, 0xd8, 0xd6, 0xd4, 0xd2, 0xd0,
	0xce, 0xcc, 0xca, 0xc8, 0xc6, 0xc4, 0xc2, 0xc0,
	0xbe, 0xbc, 0xba, 0xb8, 0xb6, 0xb4, 0xb2, 0xb0,
	0xae, 0xac, 0xaa, 0xa8, 0xa6, 0xa4, 0xa2, 0xa0,
	0x9e, 0x9c, 0x9a, 0x98, 0x96, 0x94, 0x92, 0x90,
	0x8e, 0x8c, 0x8a, 0x88, 0x86, 0x84, 0x82, 0x80,
	0x7e, 0x7c, 0x7a, 0x78, 0x76, 0x74, 0x72, 0x70,
	0x6e, 0x6c, 0x6a, 0x68, 0x66, 0x64, 0x62, 0x60,
	0x5e, 0x5c, 0x5a, 0x58, 0x56, 0x54, 0x52, 0x50,
	0x4e, 0x4c, 0x4a, 0x48, 0x46, 0x44, 0x42, 0x40,
	0x3e, 0x3c, 0x3a, 0x38, 0x36, 0x34, 0x32, 0x30,
	0x2e, 0x2c, 0x2a, 0x28, 0x26, 0x24, 0x22, 0x20,
	0x1e, 0x1c, 0x1a, 0x18, 0x16, 0x14, 0x12, 0x10,
	0x0e, 0x0c, 0x0a, 0x08, 0x06, 0x04, 0x02, 0x00
};

long espeak_rand(long min, long max)
{
	long range = max - min + 1;
	if (range <= 0)
		return min;
	return min + (long) (rand() % range);
}

void MarkerEvent(int type, unsigned int char_position, int value, int value2,
		unsigned char *out_ptr)
{
	(void) type;
	(void) char_position;
	(void) value;
	(void) value2;
	(void) out_ptr;
}

/*
 * ---------------------------------------------------------------------------
 * Default voice.  This mirrors VoiceReset() from voices.c.  The editor does not
 * need to load a full espeak voice: these are the parameters that wavegen uses
 * to scale formant peaks.
 * ---------------------------------------------------------------------------
 */

static const unsigned char default_heights[N_PEAKS] = {
	130, 128, 120, 116, 100, 100, 128, 128, 128
};
static const unsigned char default_widths[N_PEAKS] = {
	140, 128, 128, 160, 171, 171, 128, 128, 128
};
static const int breath_widths[N_PEAKS] = {
	0, 200, 200, 400, 400, 400, 600, 600, 600
};
static const int default_tone_points[12] = {
	600, 170, 1200, 135, 2000, 110, 3000, 110, -1, 0
};

static voice_t default_voice;

static void set_tone_adjust(voice_t *v, const int *points)
{
	int ix;
	int pt;
	int y;
	int freq1 = 0;
	int height1 = points[1];
	int local[12];

	memcpy(local, points, sizeof(local));

	for (pt = 0; pt < 12; pt += 2) {
		int freq2;
		int height2;

		if (local[pt] == -1) {
			local[pt] = N_TONE_ADJUST * 8;
			if (pt > 0)
				local[pt + 1] = local[pt - 1];
		}

		freq2 = local[pt] / 8;
		height2 = local[pt + 1];
		if ((freq2 - freq1) > 0) {
			for (ix = freq1; ix < freq2; ix++) {
				y = height1 + (int) ((ix - freq1)
						* (height2 - height1) / (freq2 - freq1));
				if (y > 255)
					y = 255;
				if (y < 0)
					y = 0;
				v->tone_adjust[ix] = (unsigned char) y;
			}
		}
		freq1 = freq2;
		height1 = height2;
	}
}

static void init_default_voice(int sample_rate)
{
	int pk;

	memset(&default_voice, 0, sizeof(default_voice));
	default_voice.pitch_base = 0x47000;
	default_voice.pitch_range = 4104;
	default_voice.formant_factor = 256;
	default_voice.speed_percent = 100;
	default_voice.echo_delay = 0;
	default_voice.echo_amp = 0;
	default_voice.flutter = 64;
	default_voice.n_harmonic_peaks = 5;
	default_voice.peak_shape = 0;
	default_voice.voicing = 64;
	default_voice.consonant_amp = 90;
	default_voice.consonant_ampv = 100;
	default_voice.samplerate = sample_rate;
	memset(default_voice.klattv, 0, sizeof(default_voice.klattv));
	default_voice.roughness = 2;

	for (pk = 0; pk < N_PEAKS; pk++) {
		default_voice.freq[pk] = 256;
		default_voice.freq2[pk] = 256;
		default_voice.height[pk] = default_heights[pk] * 2;
		default_voice.height2[pk] = default_voice.height[pk];
		default_voice.width[pk] = default_widths[pk] * 2;
		default_voice.breath[pk] = 0;
		default_voice.breathw[pk] = breath_widths[pk];
		default_voice.freqadd[pk] = 0;
	}

	set_tone_adjust(&default_voice, default_tone_points);
	default_voice.width[0] = (default_voice.width[0] * 105) / 100;
	voice = &default_voice;
}

/*
 * ---------------------------------------------------------------------------
 * Peak/frame conversion, following SpectFrame::MakeWaveF() and PeaksToFrame().
 * ---------------------------------------------------------------------------
 */

static void adjusted_peaks(const jeditor_synth_frame *frame, int seq_amplitude,
		peak_t *peaks)
{
	int ix;

	for (ix = 0; ix < N_PEAKS; ix++) {
		long height = (long) frame->peaks[ix][JEDITOR_PEAK_HEIGHT]
				* frame->amp_adjust * seq_amplitude;

		peaks[ix].pkfreq = frame->peaks[ix][JEDITOR_PEAK_FREQ];
		peaks[ix].pkheight = (short) (height / 10000);
		peaks[ix].pkwidth = frame->peaks[ix][JEDITOR_PEAK_WIDTH];
		peaks[ix].pkright = frame->peaks[ix][JEDITOR_PEAK_RIGHT];
		peaks[ix].klt_bw = frame->peaks[ix][JEDITOR_PEAK_KLATT_BW];
		peaks[ix].klt_ap = frame->peaks[ix][JEDITOR_PEAK_KLATT_AP];
		peaks[ix].klt_bp = frame->peaks[ix][JEDITOR_PEAK_KLATT_BP];
	}
}

static void peaks_zero(const peak_t *source, peak_t *zero)
{
	int ix;

	memcpy(zero, source, sizeof(peak_t) * N_PEAKS);
	for (ix = 0; ix < N_PEAKS; ix++)
		zero[ix].pkheight = 0;
}

static void peaks_to_frame(const jeditor_synth_frame *sp, const peak_t *peaks,
		frame_t *frame)
{
	int ix;

	memset(frame, 0, sizeof(*frame));
	frame->frflags = FRFLAG_KLATT;

	for (ix = 0; ix < 8; ix++) {
		if (ix < 7) {
			frame->ffreq[ix] = peaks[ix].pkfreq;
			frame->klatt_ap[ix] = (unsigned char) peaks[ix].klt_ap;
			frame->klatt_bp[ix] = (unsigned char) (peaks[ix].klt_bp / 2);
		}
		if (ix < 4)
			frame->bw[ix] = (unsigned char) (peaks[ix].klt_bw / 2);

		{
			int height = peaks[ix].pkheight >> 6;
			if (height < 0)
				height = 0;
			if (height > 255)
				height = 255;
			frame->fheight[ix] = (unsigned char) height;
		}

		if (ix < 6) {
			int width = peaks[ix].pkwidth >> 2;
			if (width < 0)
				width = 0;
			if (width > 255)
				width = 255;
			frame->fwidth[ix] = (unsigned char) width;

			if (ix < 3) {
				int right = peaks[ix].pkright >> 2;
				if (right < 0)
					right = 0;
				if (right > 255)
					right = 255;
				frame->fright[ix] = (unsigned char) right;
			}
		}
	}

	for (ix = 0; ix < N_KLATTP; ix++) {
		unsigned char value = (unsigned char) sp->klatt_param[ix];
		if (ix < 5)
			frame->klattp[ix] = value;
		else
			frame->klattp2[ix - 5] = value;
	}
	frame->klattp[KLATT_FNZ] =
			(unsigned char) (sp->klatt_param[KLATT_FNZ] / 2);
	if (frame->fheight[1] == 0)
		frame->klattp[KLATT_AV] -= 10;
}

/*
 * Reimplementation of SpectSeq::GetFrameLength()/SetFrameLengths().  The
 * sequence is synthesised from frame times rather than from a possibly stale
 * serialized length field, exactly like espeakedit's MakeWave().
 */
static float keyframe_length(const jeditor_synth_frame *frames, int frame_count,
		int frame)
{
	float adjust = frames[frame].length_adjust;
	int ix;

	if (frame >= frame_count - 1)
		return 0.0f;

	for (ix = frame + 1; ix < frame_count - 1; ix++) {
		if (frames[ix].keyframe)
			break;
		adjust += frames[ix].length_adjust;
	}

	return (frames[ix].time - frames[frame].time) * 1000.0f + adjust;
}

/*
 * ---------------------------------------------------------------------------
 * Wave generation.
 * ---------------------------------------------------------------------------
 */

static int pcm_reserve(jeditor_pcm *pcm, size_t extra)
{
	if (pcm->length + extra > pcm->capacity) {
		size_t capacity = pcm->capacity ? pcm->capacity : 16384;
		short *samples;

		while (capacity < pcm->length + extra)
			capacity *= 2;

		samples = realloc(pcm->samples, capacity * sizeof(short));
		if (samples == NULL)
			return -1;
		pcm->samples = samples;
		pcm->capacity = capacity;
	}
	return 0;
}

static int pcm_append(jeditor_pcm *pcm, const void *data, size_t count)
{
	if (count == 0)
		return 0;
	if (pcm_reserve(pcm, count) != 0)
		return -1;
	memcpy(pcm->samples + pcm->length, data, count * sizeof(short));
	pcm->length += count;
	return 0;
}

static void enqueue_command(intptr_t command, intptr_t a1, intptr_t a2,
		intptr_t a3)
{
	wcmdq[wcmdq_tail][0] = command;
	wcmdq[wcmdq_tail][1] = a1;
	wcmdq[wcmdq_tail][2] = a2;
	wcmdq[wcmdq_tail][3] = a3;
	WcmdqInc();
}

static int drain_queue(jeditor_pcm *pcm)
{
	unsigned char buffer[4096];
	int finished = 0;

	while (!finished) {
		out_ptr = buffer;
		out_end = buffer + sizeof(buffer);
		finished = WavegenFill();
		if (pcm_append(pcm, buffer, (size_t) (out_ptr - buffer) / 2) != 0)
			return -1;
	}
	return 0;
}

static int synth_segment(int sample_rate, int length_ms,
		const jeditor_synth_frame *frame1, const peak_t *peaks1,
		const jeditor_synth_frame *frame2, const peak_t *peaks2,
		jeditor_pcm *pcm)
{
	frame_t fr1;
	frame_t fr2;
	int length_samples = (int) (((long long) length_ms * sample_rate) / 1000);

	if (length_samples < 1)
		length_samples = 1;
	/* WCMD_SPECT stores the sample count in 16 bits. */
	if (length_samples > 0xffff)
		length_samples = 0xffff;

	peaks_to_frame(frame1, peaks1, &fr1);
	peaks_to_frame(frame2, peaks2, &fr2);

	enqueue_command(WCMD_SPECT, length_samples, (intptr_t) &fr1,
			(intptr_t) &fr2);
	return drain_queue(pcm);
}

int jeditor_synthesize_spectseq(const jeditor_synth_frame *frames,
		int frame_count, int amplitude, int duration_ms,
		const unsigned char *pitch_env, int sample_rate, jeditor_pcm *pcm)
{
	unsigned char env[128];
	int *keyframes = NULL;
	int keyframe_count = 0;
	float total_length = 0.0f;
	float length_factor = 1.0f;
	int pitch_samples;
	int ix;
	int result = -1;

	if (frames == NULL || frame_count <= 0 || pcm == NULL)
		return -1;

	memset(pcm, 0, sizeof(*pcm));

	if (sample_rate <= 0)
		sample_rate = 22050;

	keyframes = malloc(sizeof(int) * (size_t) frame_count);
	if (keyframes == NULL)
		return -1;

	for (ix = 0; ix < frame_count; ix++) {
		if (frames[ix].keyframe) {
			float length = keyframe_length(frames, frame_count, ix);

			keyframes[keyframe_count++] = ix;
			total_length += length;
		}
	}

	if (keyframe_count == 0) {
		free(keyframes);
		return -1;
	}

	WavegenInit(sample_rate, 0);
	init_default_voice(sample_rate);
	WavegenSetVoice(voice);
	InitBreath();
	WcmdqStop();

	if (pitch_env != NULL)
		memcpy(env, pitch_env, sizeof(env));
	else
		memcpy(env, env_fall, sizeof(env));

	if (keyframe_count == 1 || total_length <= 0.0f) {
		/* SpectFrame::MakeWaveF(): fade in, sustain, fade out. */
		int frame_index = keyframes[0];
		const jeditor_synth_frame *frame = &frames[frame_index];
		peak_t peaks[N_PEAKS];
		peak_t zero[N_PEAKS];
		int sustain = (duration_ms > 0) ? duration_ms : 200;

		adjusted_peaks(frame, amplitude, peaks);
		peaks_zero(peaks, zero);

		pitch_samples = (sustain * sample_rate) / 1000 + 50;
		enqueue_command(WCMD_PITCH, pitch_samples, (intptr_t) env,
				(9 << 16) | 44);

		if (synth_segment(sample_rate, 20, frame, zero, frame, peaks, pcm) != 0)
			goto done;
		if (synth_segment(sample_rate, sustain, frame, peaks, frame, peaks,
				pcm) != 0)
			goto done;
		if (synth_segment(sample_rate, 30, frame, peaks, frame, zero, pcm) != 0)
			goto done;
	} else {
		float scaled_length = total_length;

		/* SpectSeq::MakeWave(): honour the sequence duration, if set. */
		if (duration_ms > 0 && duration_ms < 40000) {
			length_factor = (float) duration_ms / total_length;
			scaled_length = total_length * length_factor;
		}

		pitch_samples = (int) ((scaled_length + 50.0f) * sample_rate / 1000.0f);
		if (pitch_samples < 1)
			pitch_samples = 1;
		enqueue_command(WCMD_PITCH, pitch_samples, (intptr_t) env,
				(9 << 16) | 44);

		for (ix = 1; ix < keyframe_count; ix++) {
			const jeditor_synth_frame *frame1 = &frames[keyframes[ix - 1]];
			const jeditor_synth_frame *frame2 = &frames[keyframes[ix]];
			peak_t peaks1[N_PEAKS];
			peak_t peaks2[N_PEAKS];
			int length = (int) (keyframe_length(frames, frame_count,
					keyframes[ix - 1]) * length_factor);

			adjusted_peaks(frame1, amplitude, peaks1);
			adjusted_peaks(frame2, amplitude, peaks2);

			if (synth_segment(sample_rate, length, frame1, peaks1, frame2,
					peaks2, pcm) != 0)
				goto done;
		}

		{
			int last = keyframes[keyframe_count - 1];
			const jeditor_synth_frame *frame = &frames[last];
			peak_t peaks[N_PEAKS];
			peak_t zero[N_PEAKS];

			adjusted_peaks(frame, amplitude, peaks);
			peaks_zero(peaks, zero);

			if (synth_segment(sample_rate, 30, frame, peaks, frame, zero,
					pcm) != 0)
				goto done;
		}
	}

	result = (pcm->length > 0) ? 0 : -1;

done:
	free(keyframes);
	if (result != 0) {
		jeditor_pcm_free(pcm);
	}
	return result;
}

void jeditor_pcm_free(jeditor_pcm *pcm)
{
	if (pcm == NULL)
		return;
	free(pcm->samples);
	pcm->samples = NULL;
	pcm->length = 0;
	pcm->capacity = 0;
}
