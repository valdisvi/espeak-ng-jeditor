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

	private String name;
	private int duration;
	private Map<Integer, Integer> frequencies;
	private int type = TYPE_UNKNOWN;
	private int stress = STRESS_NONE;
	private boolean wordStart;
	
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
		this.frequencies = frequencies;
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

}
