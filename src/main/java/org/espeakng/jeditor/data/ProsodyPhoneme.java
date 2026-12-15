package org.espeakng.jeditor.data;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

public class ProsodyPhoneme implements Serializable {

	private static final long serialVersionUID = -8750162848955429411L;

	/** eSpeak phoneme type (phVOWEL, phPAUSE, phLIQUID, ...). -1 if unknown. */
	public static final int TYPE_UNKNOWN = -1;

	/** eSpeak uses 0 for unstressed and 4 for primary stress. */
	public static final int STRESS_NONE = 0;

	/** Pitch envelope shapes offered by the Prosody context menu. */
	public static final String[] ENVELOPE_NAMES = { "fall", "rise", "fall-rise",
			"fall-rise 2", "rise-fall", "fall-rise 3", "fall-rise 4", "fall 2",
			"rise 2", "rise-fall-rise" };

	private String name;
	private int duration;
	private int originalDuration;
	private int lengthMod = 100;
	private Map<Integer, Integer> frequencies;
	private Map<Integer, Integer> originalFrequencies;
	private int type = TYPE_UNKNOWN;
	private int stress = STRESS_NONE;
	private boolean wordStart;
	private int env = 0;
	private int amplitude = 20;
	
	/**
	 * @param name
	 * @param duration
	 * @param frequencies
	 */
	public ProsodyPhoneme(String name, int duration, Map<Integer, Integer> frequencies) {
		this(name, duration, frequencies, TYPE_UNKNOWN, STRESS_NONE, false);
	}
	
	/**
	 * @param name
	 * @param duration
	 */
	public ProsodyPhoneme(String name, int duration) {
		this(name, duration, new HashMap<Integer, Integer>());
	}

	/**
	 * @param name       phoneme mnemonic, for example {@code a} or {@code oU}
	 * @param duration   phoneme duration in milliseconds
	 * @param frequencies pitch contour as percent-of-phoneme to pitch in Hz
	 * @param type       eSpeak phoneme type, see {@code phVOWEL} etc.
	 * @param stress     stress level, 0 for unstressed
	 * @param wordStart  true if this phoneme starts a word
	 */
	public ProsodyPhoneme(String name, int duration, Map<Integer, Integer> frequencies, int type, int stress,
			boolean wordStart) {
		this.name = name;
		this.duration = duration;
		this.originalDuration = duration;
		this.frequencies = frequencies == null ? new HashMap<Integer, Integer>() : frequencies;
		this.originalFrequencies = new java.util.TreeMap<Integer, Integer>(this.frequencies);
		this.type = type;
		this.stress = stress;
		this.wordStart = wordStart;
	}


	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public int getDuration() {
		return duration;
	}

	public void setDuration(int duration) {
		this.duration = duration;
	}

	public Map<Integer, Integer> getFrequencies() {
		return frequencies;
	}

	public void setFrequencies(Map<Integer, Integer> frequencies) {
		this.frequencies = frequencies;
	}

	public int getType() {
		return type;
	}

	public void setType(int type) {
		this.type = type;
	}

	public int getStress() {
		return stress;
	}

	public void setStress(int stress) {
		this.stress = stress;
	}

	public boolean isWordStart() {
		return wordStart;
	}

	public void setWordStart(boolean wordStart) {
		this.wordStart = wordStart;
	}

	public int getOriginalDuration() {
		return originalDuration;
	}

	public int getLengthMod() {
		return lengthMod;
	}

	/**
	 * Changes the length modifier (percent of the original phoneme length),
	 * updating {@link #getDuration()} accordingly.
	 */
	public void setLengthMod(int lengthMod) {
		if (lengthMod < 1)
			lengthMod = 1;
		if (lengthMod > 500)
			lengthMod = 500;
		this.lengthMod = lengthMod;
		this.duration = (int) Math.round(originalDuration * lengthMod / 100.0);
	}

	public int getEnv() {
		return env;
	}

	public void setEnv(int env) {
		if (env < 0)
			env = 0;
		if (env >= ENVELOPE_NAMES.length)
			env = ENVELOPE_NAMES.length - 1;
		this.env = env;
	}

	public String getEnvName() {
		return ENVELOPE_NAMES[env];
	}

	public int getAmplitude() {
		return amplitude;
	}

	public void setAmplitude(int amplitude) {
		if (amplitude < 0)
			amplitude = 0;
		if (amplitude > 40)
			amplitude = 40;
		this.amplitude = amplitude;
	}

	public Map<Integer, Integer> getOriginalFrequencies() {
		return originalFrequencies;
	}

	/** Shifts the pitch contour up or down by a percentage (Up/Down keys). */
	public void shiftPitch(double percent) {
		if (frequencies == null)
			return;
		double factor = 1.0 + percent / 100.0;
		for (Map.Entry<Integer, Integer> entry : frequencies.entrySet()) {
			int value = entry.getValue() == null ? 0 : entry.getValue();
			entry.setValue((int) Math.round(value * factor));
		}
	}

	/**
	 * Widens or narrows the pitch contour around its average (Ctrl+Up/Down).
	 */
	public void changePitchRange(double percent) {
		if (frequencies == null || frequencies.isEmpty())
			return;
		double average = 0.0;
		for (Integer value : frequencies.values())
			average += value == null ? 0 : value;
		average /= frequencies.size();
		double factor = 1.0 + percent / 100.0;
		for (Map.Entry<Integer, Integer> entry : frequencies.entrySet()) {
			int value = entry.getValue() == null ? 0 : entry.getValue();
			double updated = average + (value - average) * factor;
			entry.setValue((int) Math.round(updated));
		}
	}

	/** Average pitch of the current contour, or 0 when unvoiced. */
	public double getAveragePitch() {
		if (frequencies == null || frequencies.isEmpty())
			return 0.0;
		double sum = 0.0;
		int count = 0;
		for (Integer value : frequencies.values()) {
			if (value != null && value > 0) {
				sum += value;
				count++;
			}
		}
		return count == 0 ? 0.0 : sum / count;
	}

	/** Average pitch of the original contour, or 0 when unvoiced. */
	public double getOriginalAveragePitch() {
		if (originalFrequencies == null || originalFrequencies.isEmpty())
			return 0.0;
		double sum = 0.0;
		int count = 0;
		for (Integer value : originalFrequencies.values()) {
			if (value != null && value > 0) {
				sum += value;
				count++;
			}
		}
		return count == 0 ? 0.0 : sum / count;
	}

}
