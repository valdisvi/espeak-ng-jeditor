#ifndef JEDITOR_SPECTSEQ_SYNTH_H
#define JEDITOR_SPECTSEQ_SYNTH_H

#include <stddef.h>

/*
 * Minimal, JNI-independent description of the spectral data needed to
 * synthesise a phoneme preview.  Keeping this free of espeak-ng headers makes
 * it easy to marshal from Java.
 */

#define JEDITOR_SYNTH_PEAKS 9
#define JEDITOR_SYNTH_KLATT 14

/* Peak indices: pkfreq, pkheight, pkwidth, pkright, klt_bw, klt_ap, klt_bp */
#define JEDITOR_PEAK_FREQ 0
#define JEDITOR_PEAK_HEIGHT 1
#define JEDITOR_PEAK_WIDTH 2
#define JEDITOR_PEAK_RIGHT 3
#define JEDITOR_PEAK_KLATT_BW 4
#define JEDITOR_PEAK_KLATT_AP 5
#define JEDITOR_PEAK_KLATT_BP 6

typedef struct {
	int keyframe;
	int amp_adjust;
	float length_adjust; /* per-frame timing adjustment, milliseconds */
	float time;          /* frame start time, seconds */
	short peaks[JEDITOR_SYNTH_PEAKS][7];
	short klatt_param[JEDITOR_SYNTH_KLATT];
} jeditor_synth_frame;

typedef struct {
	short *samples;
	size_t length;   /* number of 16-bit samples */
	size_t capacity; /* allocated number of samples */
} jeditor_pcm;

/*
 * Synthesises the given keyframe sequence with espeak-ng's wave generator and
 * returns mono 16-bit PCM in pcm.  The caller owns pcm->samples and must free
 * it with jeditor_pcm_free().  Returns 0 on success, non-zero on failure.
 */
int jeditor_synthesize_spectseq(const jeditor_synth_frame *frames,
		int frame_count, int amplitude, int duration_ms,
		const unsigned char *pitch_env, int sample_rate, jeditor_pcm *pcm);

void jeditor_pcm_free(jeditor_pcm *pcm);

#endif
