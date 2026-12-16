package org.espeakng.jeditor.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

import org.espeakng.jeditor.EspeakNgData;
import org.espeakng.jeditor.jni.ESpeakService;
import org.espeakng.jeditor.jni.Peak_t;
import org.espeakng.jeditor.jni.PitchEnvelope;
import org.espeakng.jeditor.jni.SpectSeq;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FeatureSupportTest {

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	@Test
	public void pitchEnvelopeStandardAndSave() throws Exception {
		PitchEnvelope envelope = Pitchenv.createDefault();
		Pitchenv.setStandard(envelope);
		assertEquals((short) 0xff, envelope.env[0]);
		assertEquals((short) 0x00, envelope.env[127]);

		File file = temp.newFile("env.txt");
		Pitchenv.savePitchenv(envelope, file);
		List<String> lines = Files.readAllLines(file.toPath(),
				StandardCharsets.US_ASCII);
		assertEquals(8, lines.size());
		assertTrue(lines.get(0).startsWith(" 0xff, 0xfd,"));
		assertTrue(lines.get(7).endsWith(" 0x02, 0x00,"));
	}

	@Test
	public void pitchEnvelopeFromFrames() {
		List<SpectFrameModel> frames = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			SpectFrameModel frame = new SpectFrameModel();
			frame.time = i * 0.05;
			frame.pitch = 100 + i * 10;
			frames.add(frame);
		}
		PitchEnvelope envelope = new PitchEnvelope();
		Pitchenv.makePitchenv(frames, envelope);
		assertEquals(100, envelope.pitch1);
		assertEquals(130, envelope.pitch2);
		assertEquals((short) 0, envelope.env[0]);
		assertEquals((short) 255, envelope.env[127]);
		assertTrue(envelope.env[64] > 0 && envelope.env[64] < 255);
	}

	@Test
	public void voiceAdjustmentParsesFormantsAndScalesPeaks() throws Exception {
		File voice = temp.newFile("voice");
		Files.write(voice.toPath(),
				("formant 0 115 80 150\nformant 1 105 80 160\n"
						+ "formant 2 100 70 150 150\n")
						.getBytes(StandardCharsets.UTF_8));
		VoiceFormant adjustment = VoiceFormant.loadVoice(voice);
		assertEquals((int) (115 * 2.56001), adjustment.freq[0]);
		assertEquals((int) (80 * 2.56001), adjustment.height[0]);

		SpectFrameModel frame = new SpectFrameModel();
		frame.peaks = new Peak_t[9];
		for (int i = 0; i < frame.peaks.length; i++)
			frame.peaks[i] = new Peak_t((short) 1000, (short) 2000,
					(short) 500, (short) 500, (short) 0, (short) 0,
					(short) 0);
		adjustment.applyVoiceMods(frame);
		assertEquals((short) ((1000 * adjustment.freq[0]) / 256),
				frame.peaks[0].pkfreq);
		assertEquals((short) ((2000 * adjustment.height[0]) / 256),
				frame.peaks[0].pkheight);
	}

	@Test
	public void spectrumSynthesizerProducesWav() {
		SpectFrameModel frame = new SpectFrameModel();
		frame.nx = 6;
		frame.dx = 120;
		frame.pitch = 120;
		frame.spect_data = new int[] { 1000, 500, 300, 200, 100, 50 };
		byte[] wav = MakeWave.makeWaveF(frame, 50);
		assertNotNull(wav);
		assertTrue(wav.length > 44);
		assertEquals('R', wav[0]);
		assertEquals('I', wav[1]);
		assertEquals('F', wav[2]);
		assertEquals('F', wav[3]);
	}

	@Test
	public void dictionaryToolsSortFormatAndConvert() throws Exception {
		File dir = temp.newFolder("dict");
		File rules = new File(dir, "en_rules");
		Files.write(rules.toPath(),
				"//sort\nzeta\tz\n(abc) alpha\tA\nbeta\tB\n//endsort\nend\n"
						.getBytes(StandardCharsets.UTF_8));
		int sections = Extras.dictionarySort(dir, "en",
				new ArrayList<File>());
		assertEquals(1, sections);
		String sorted = new String(
				Files.readAllBytes(new File(dir, "en_rules_sorted").toPath()),
				StandardCharsets.UTF_8);
		assertTrue(sorted.indexOf("(abc) alpha") < sorted.indexOf("beta"));
		assertTrue(sorted.indexOf("beta") < sorted.indexOf("zeta"));

		File formatRules = new File(dir, "en_rules");
		Files.write(formatRules.toPath(),
				".group test\nfoo\tbar\tphon\n(ab) foo (cd) bar to\n"
						.getBytes(StandardCharsets.UTF_8));
		Extras.dictionaryFormat(dir, "en");
		List<String> lines = Files.readAllLines(formatRules.toPath(),
				StandardCharsets.UTF_8);
		assertTrue(lines.get(1).startsWith("        foo        bar"));
		assertTrue(lines.get(2).startsWith("   (ab) foo (cd)   bar"));

		File source = new File(dir, "ru_word");
		Files.write(source.toPath(), new byte[] { (byte) 0xf0, (byte) 0xd2,
				(byte) 0xc9, (byte) 0xd7, (byte) 0xc5, (byte) 0xd4 });
		File utf8 = Extras.convertToUtf8(source, "ru");
		assertEquals("Привет", new String(Files.readAllBytes(utf8.toPath()),
				StandardCharsets.UTF_8));

		// Voice ids may carry a family namespace prefix (zle/ru).
		File namespaced = new File(dir, "ru_word2");
		Files.write(namespaced.toPath(), new byte[] { (byte) 0xf0, (byte) 0xd2,
				(byte) 0xc9, (byte) 0xd7, (byte) 0xc5, (byte) 0xd4 });
		File namespacedUtf8 = Extras.convertToUtf8(namespaced, "zle/ru");
		assertEquals("Привет", new String(
				Files.readAllBytes(namespacedUtf8.toPath()),
				StandardCharsets.UTF_8));

		// Turkish uses ISO-8859-9 rather than Latin-1 for 0xF0 (ğ).
		File turkish = new File(dir, "tr_word");
		Files.write(turkish.toPath(), new byte[] { (byte) 0xf0 });
		File turkishUtf8 = Extras.convertToUtf8(turkish, "trk/tr");
		assertEquals("ğ", new String(Files.readAllBytes(turkishUtf8.toPath()),
				StandardCharsets.UTF_8));
	}

	@Test
	public void prosodyPhonemeEditing() {
		TreeMap<Integer, Integer> contour = new TreeMap<>();
		contour.put(0, 120);
		contour.put(100, 100);
		ProsodyPhoneme phoneme = new ProsodyPhoneme("a", 160, contour, 2, 4,
				true);
		phoneme.setLengthMod(150);
		assertEquals(240, phoneme.getDuration());
		phoneme.setEnv(2);
		assertEquals(2, phoneme.getEnv());
		phoneme.setAmplitude(30);
		assertEquals(30, phoneme.getAmplitude());
		double before = phoneme.getAveragePitch();
		phoneme.shiftPitch(10);
		assertTrue(phoneme.getAveragePitch() > before);
	}

	@Test
	public void saveSelectionWritesOnlySelectedFrames() throws Exception {
		EspeakNgData.assumeEspeakNg();
		File source = EspeakNgData.file("phsource/vowel/aa");
		Assume.assumeTrue("vowel file not found",
				source != null && source.isFile());
		SpectSeqModel phoneme = new SpectSeqModel(source);
		List<SpectFrameModel> frames = phoneme.getFrameList();
		Assume.assumeTrue("not enough frames", frames.size() >= 3);
		for (SpectFrameModel frame : frames)
			frame.selected = false;
		frames.get(1).selected = true;
		frames.get(2).selected = true;

		File out = temp.newFile("selection");
		assertEquals(0, SpectSeqSave.saveSelection(phoneme, out));
		SpectSeq saved = new SpectSeq();
		ESpeakService.nativeGetSpectSeq(saved, out.getAbsolutePath());
		assertEquals(2, saved.numframes);
		assertEquals(phoneme.spect.max_y, saved.max_y);
	}
}
