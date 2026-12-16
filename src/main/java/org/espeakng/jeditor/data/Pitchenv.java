package org.espeakng.jeditor.data;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.espeakng.jeditor.jni.PitchEnvelope;

/**
 * Computes, edits and stores the 128-point pitch envelope used by the spectral
 * editor. This is a port of espeakedit's {@code SpectSeq::MakePitchenv()} and
 * {@code SpectDisplay::SavePitchenv()}.
 */
public final class Pitchenv {

	/** 128 points, 0..255, fall from high to low pitch (env_fall in intonation.cpp). */
	public static final short[] STANDARD = {
			0xff, 0xfd, 0xfa, 0xf8, 0xf6, 0xf4, 0xf2, 0xf0, 0xee, 0xec, 0xea, 0xe8, 0xe6, 0xe4, 0xe2, 0xe0,
			0xde, 0xdc, 0xda, 0xd8, 0xd6, 0xd4, 0xd2, 0xd0, 0xce, 0xcc, 0xca, 0xc8, 0xc6, 0xc4, 0xc2, 0xc0,
			0xbe, 0xbc, 0xba, 0xb8, 0xb6, 0xb4, 0xb2, 0xb0, 0xae, 0xac, 0xaa, 0xa8, 0xa6, 0xa4, 0xa2, 0xa0,
			0x9e, 0x9c, 0x9a, 0x98, 0x96, 0x94, 0x92, 0x90, 0x8e, 0x8c, 0x8a, 0x88, 0x86, 0x84, 0x82, 0x80,
			0x7e, 0x7c, 0x7a, 0x78, 0x76, 0x74, 0x72, 0x70, 0x6e, 0x6c, 0x6a, 0x68, 0x66, 0x64, 0x62, 0x60,
			0x5e, 0x5c, 0x5a, 0x58, 0x56, 0x54, 0x52, 0x50, 0x4e, 0x4c, 0x4a, 0x48, 0x46, 0x44, 0x42, 0x40,
			0x3e, 0x3c, 0x3a, 0x38, 0x36, 0x34, 0x32, 0x30, 0x2e, 0x2c, 0x2a, 0x28, 0x26, 0x24, 0x22, 0x20,
			0x1e, 0x1c, 0x1a, 0x18, 0x16, 0x14, 0x12, 0x10, 0x0e, 0x0c, 0x0a, 0x08, 0x06, 0x04, 0x02, 0x00
	};

	private Pitchenv() {
	}

	public static PitchEnvelope createDefault() {
		PitchEnvelope envelope = new PitchEnvelope();
		setMonotone(envelope);
		envelope.pitch1 = 80;
		envelope.pitch2 = 120;
		return envelope;
	}

	public static void setStandard(PitchEnvelope envelope) {
		System.arraycopy(STANDARD, 0, envelope.env, 0, 128);
	}

	public static void setMonotone(PitchEnvelope envelope) {
		for (int i = 0; i < 128; i++)
			envelope.env[i] = 127;
	}

	/**
	 * Port of {@code SpectSeq::MakePitchenv()}: builds the envelope from the
	 * frame pitch values using polynomial interpolation. If there is not
	 * enough pitch information the reference defaults are used (80..120 Hz).
	 */
	public static void makePitchenv(List<SpectFrameModel> frames, PitchEnvelope envelope) {
		if (envelope == null)
			return;
		for (int i = 0; i < 128; i++)
			envelope.env[i] = 127;

		if (frames == null || frames.isEmpty()) {
			envelope.pitch1 = 80;
			envelope.pitch2 = 120;
			return;
		}

		double min = 8000;
		double max = 0;
		double tStart = -1;
		double tEnd = 0;
		int nx = 0;

		for (SpectFrameModel frame : frames) {
			if (frame == null)
				continue;
			double f = frame.pitch;
			if (f == 0)
				continue;
			nx++;
			tEnd = frame.time;
			if (tStart < 0)
				tStart = tEnd;
			if (f < min)
				min = f;
			if (f > max)
				max = f;
		}

		double diff = max - min;
		double tDiff = tEnd - tStart;
		if (nx < 2 || diff <= 0 || tDiff <= 0) {
			envelope.pitch1 = 80;
			envelope.pitch2 = 120;
			return;
		}

		envelope.pitch1 = (int) min;
		envelope.pitch2 = (int) max;

		float[] ax = new float[nx + 4];
		float[] ay = new float[nx + 4];
		nx = 0;
		for (SpectFrameModel frame : frames) {
			if (frame == null)
				continue;
			double f = frame.pitch;
			if (f == 0)
				continue;
			nx++;
			ax[nx] = (float) ((frame.time - tStart) * 128.0 / tDiff);
			ay[nx] = (float) ((f - min) * 255.0 / diff);
		}

		ax[0] = 0f;
		ay[0] = ay[1];

		envelope.env[0] = (short) clampByte((int) ay[1]);
		envelope.env[127] = (short) clampByte((int) ay[nx]);

		int xx = 1;
		for (int x = 1; x < 127; x++) {
			while ((ax[xx] < x) && (xx < nx))
				xx++;
			double yy;
			if (xx < 3)
				yy = polint(ax, ay, xx - 1, 3, (float) x);
			else if (xx > nx - 1)
				yy = polint(ax, ay, xx - 2, 3, (float) x);
			else
				yy = polint(ax, ay, xx - 2, 4, (float) x);

			int y = (int) yy;
			envelope.env[x] = (short) clampByte(y);
		}
	}

	private static int clampByte(int value) {
		if (value < 0)
			return 0;
		if (value > 255)
			return 255;
		return value;
	}

	/**
	 * Port of espeakedit's {@code polint()}. The reference function treats
	 * the arrays as 1-based with {@code xa[1..n]}; {@code start} selects the
	 * 1-based offset in the 0-based Java arrays, so the window starts at
	 * {@code xa[start + 1]}.
	 */
	static float polint(float[] xa, float[] ya, int start, int n, float x) {
		float[] c = new float[n + 1];
		float[] d = new float[n + 1];
		int ns = 1;

		float dif = Math.abs(x - xa[start + 1]);
		for (int i = 1; i <= n; i++) {
			float dift = Math.abs(x - xa[start + i]);
			if (dift < dif) {
				ns = i;
				dif = dift;
			}
			c[i] = ya[start + i];
			d[i] = ya[start + i];
		}

		float y = ya[start + ns];
		ns--;
		for (int m = 1; m < n; m++) {
			for (int i = 1; i <= n - m; i++) {
				float ho = xa[start + i] - x;
				float hp = xa[start + i + m] - x;
				float w = c[i + 1] - d[i];
				float den = ho - hp;
				if (den == 0.0f)
					return ya[start + 2];
				den = w / den;
				d[i] = hp * den;
				c[i] = ho * den;
			}
			y += (2 * ns < (n - m) ? c[ns + 1] : d[ns--]);
		}
		return y;
	}

	/**
	 * Writes the pitch envelope as a C initializer block, matching
	 * {@code SpectDisplay::SavePitchenv()}.
	 */
	public static void savePitchenv(PitchEnvelope envelope, File file) throws IOException {
		if (envelope == null || file == null)
			return;
		try (Writer writer = new BufferedWriter(
				new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.US_ASCII))) {
			for (int ix = 0; ix < 128; ix++) {
				writer.write(String.format(" 0x%02x,", envelope.env[ix] & 0xff));
				if ((ix & 0xf) == 0xf)
					writer.write('\n');
			}
		}
	}
}
