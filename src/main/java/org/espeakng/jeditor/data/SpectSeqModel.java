package org.espeakng.jeditor.data;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayList;

import org.espeakng.jeditor.jni.ESpeakService;
import org.espeakng.jeditor.jni.Peak_t;
import org.espeakng.jeditor.jni.PitchEnvelope;
import org.espeakng.jeditor.jni.SpectFrame;
import org.espeakng.jeditor.jni.SpectSeq;
/**
 * This class is the main object that program works on, contains loaded SpectSeq, and some fields
 * with the same values of this SpectSeq, and generated frames and graphs for this SpectSeq, etc
 * 
 */
public class SpectSeqModel{
	SpectSeq spect = new SpectSeq();
	public String type; // Type-name of file (SPECTSEQ,SPECTSEK,SPECTSQ2)
	public int file_format;
	public int name_length;
	public int n;
	public int amplitude;
	public int max_y;
	public String fileName;
	private ArrayList<SpectFrameModel> frameList;
	private SpectDisplay graph;
	public String path;
	/** Pitch envelope of this sequence, editable in the Spect tab. */
	public PitchEnvelope pitchEnvelope;


	/**
	 * Constructor for SpectSeqModel, it loads SpectSeq, from given file using JNI implementation,
	 * then uses that data to create frames and graph, etc.
	 * 
	 * @param file - phoneme file to be loaded
	 */
	public SpectSeqModel(File file) {
		path = file.getAbsolutePath();
		ESpeakService.nativeGetSpectSeq(spect, path);
		file_format = spect.file_format;
		fileName = spect.name;
		n = spect.numframes;
		amplitude = spect.amplitude;
		max_y = spect.max_y;
		frameList = new ArrayList<SpectFrameModel>();
		name_length = spect.name.length();

		for (int i = 0; i < n; i++) {
			// SpectFrame *frame = new SpectFrame;
			SpectFrameModel newFrame = new SpectFrameModel();
			// Call SPECTSEQ type load
			if ((file_format == 0) || (file_format == 1) || (file_format == 2)) {
				newFrame.load(spect.frames[i], file_format, max_y, amplitude);
			}
			frameList.add(newFrame);
		}
		if (!file.exists())
			assert false : "From SpectSeqModel class. File doesn't exist.";

		// LoadSpectSeq() does not initialise the pitch envelope, so derive it
		// from the frame pitch values like espeakedit's MakePitchenv().
		makePitchenv();

		graph = new SpectDisplay(file.getName(), frameList, this);

	}
	/**
	 * Getter for graph
	 * 
	 * @return graph
	 */
	public SpectDisplay getSpectDisplay() {
		return graph;
	}
	/**
	 * Calls graph method of the same name, to load first frame
	 */
	public void loadFirstFrame() {
		graph.selectFirstFrame();
	}
	/**
	 * Calls graph method passing 1 as argument to zoom in
	 */
	public void doZoomIn() {
		graph.onZoom(1);
	}
	/**
	 * Calls graph method passing -1 as argument to zoom out
	 */
	public void doZoomOut() {
		graph.onZoom(-1);
	}

	/**
	 * Custom byte wrapping method e.g. ByteOrder.LITTLE_ENDIAN
	 * @param inc
	 * @return
	 */
	public static int byteWrapper(byte[] inc) {
		int value = 0;
		byte[] wrpd = new byte[inc.length];
		for (int i = 0; i < inc.length; i++) {
			wrpd[i] = inc[(inc.length - 1) - i];
		}

		if (inc.length >= 4)
			value = ByteBuffer.wrap(wrpd).getInt();
		if (inc.length < 4)
			value = ByteBuffer.wrap(wrpd).getShort();
		return value;
	}

	public ArrayList<SpectFrameModel> getFrameList() {
		return this.frameList;
	}

	/**
	 * Synchronises the GUI frame data back into {@link #spect} and prepares the
	 * sequence to be written to {@code file}.
	 *
	 * <p>GUI edits are performed on {@link SpectFrameModel} objects. Most of their data is
	 * shared by reference with the underlying {@link SpectFrame}s, but marker
	 * bits, the amplitude adjustment, the keyframe flag and the derived frame
	 * lengths are not, so they have to be copied back explicitly.</p>
	 *
	 * @param file target file; its name becomes the embedded sequence name
	 */
	public void prepareForSave(File file) {
		if (frameList == null || file == null)
			return;

		String name = fileStem(file);

		spect.name = name;
		spect.file_format = 2; // include Klatt data, like espeakedit
		file_format = 2;
		fileName = name;
		name_length = name.length();

		synchroniseFrames();
		syncPitchEnvelope();
	}

	/**
	 * Synchronises the GUI frame data into {@link #spect} without changing the
	 * sequence name. This is used before playing the edited sequence.
	 */
	public void prepareForPlayback() {
		synchroniseFrames();
		syncPitchEnvelope();
	}

	/**
	 * Recomputes the pitch envelope from the current frame pitch values,
	 * mirroring {@code SpectSeq::MakePitchenv()} called when a file is opened.
	 */
	public void makePitchenv() {
		if (pitchEnvelope == null)
			pitchEnvelope = new PitchEnvelope();
		Pitchenv.makePitchenv(frameList, pitchEnvelope);
		syncPitchEnvelope();
	}

	/** Assigns the envelope that playback and saving should use. */
	public void setPitchEnvelope(PitchEnvelope envelope) {
		if (envelope == null)
			return;
		pitchEnvelope = envelope;
		syncPitchEnvelope();
	}

	public PitchEnvelope getPitchEnvelope() {
		if (pitchEnvelope == null)
			makePitchenv();
		return pitchEnvelope;
	}

	private void syncPitchEnvelope() {
		if (pitchEnvelope == null)
			return;
		spect.pitchenv = pitchEnvelope;
		spect.pitch1 = pitchEnvelope.pitch1;
		spect.pitch2 = pitchEnvelope.pitch2;
	}

	/**
	 * Builds a SpectSeq containing only the frames marked as selected, as used
	 * by File -> Save Selection. The sequence name and vertical scale are kept.
	 */
	public SpectSeq buildSelectionSpectSeq() {
		if (frameList == null)
			return null;
		synchroniseFrames();
		syncPitchEnvelope();

		int count = 0;
		for (SpectFrameModel frame : frameList) {
			if (frame != null && frame.selected)
				count++;
		}

		SpectSeq selection = new SpectSeq();
		selection.numframes = count;
		selection.amplitude = spect.amplitude;
		selection.spare = spect.spare;
		selection.name = spect.name;
		selection.pitch1 = spect.pitch1;
		selection.pitch2 = spect.pitch2;
		selection.duration = spect.duration;
		selection.grid = spect.grid;
		selection.bass_reduction = spect.bass_reduction;
		selection.max_x = spect.max_x;
		selection.max_y = spect.max_y;
		selection.file_format = 2;
		selection.pitchenv = pitchEnvelope;
		selection.frames = new SpectFrame[count];

		int index = 0;
		for (int i = 0; i < frameList.size(); i++) {
			SpectFrameModel frame = frameList.get(i);
			if (frame == null || !frame.selected)
				continue;
			if (spect.frames != null && i < spect.frames.length && spect.frames[i] != null)
				selection.frames[index++] = spect.frames[i];
			else {
				SpectFrame mirror = new SpectFrame();
				syncFrame(frame, mirror);
				selection.frames[index++] = mirror;
			}
		}
		selection.numframes = index;
		return selection;
	}

	/**
	 * Sets the amplitude adjustment for the whole sequence. Like the
	 * sequence-level "% amp" field in espeakedit, this scales every frame.
	 *
	 * @param amplitude sequence amplitude in percent
	 */
	public void setSequenceAmplitude(int amplitude) {
		this.amplitude = amplitude;
		spect.amplitude = (short) amplitude;
	}

	/**
	 * Sets the duration override for the whole sequence. A value of zero lets
	 * the synthesiser derive the length from the keyframe times.
	 *
	 * @param duration sequence duration in milliseconds
	 */
	public void setSequenceDuration(int duration) {
		spect.duration = duration;
	}

	/**
	 * Copies GUI frame edits into the native mirror and recomputes the frame
	 * lengths needed by the synthesizer.
	 */
	private void synchroniseFrames() {
		if (frameList == null)
			return;

		int count = frameList.size();
		spect.numframes = count;
		n = count;
		amplitude = spect.amplitude;
		max_y = spect.max_y;

		if (spect.frames == null || spect.frames.length < count) {
			SpectFrame[] frames = new SpectFrame[count];
			if (spect.frames != null)
				System.arraycopy(spect.frames, 0, frames, 0,
						spect.frames.length);
			spect.frames = frames;
		}

		for (int i = 0; i < count; i++) {
			if (spect.frames[i] == null)
				spect.frames[i] = new SpectFrame();
			syncFrame(frameList.get(i), spect.frames[i]);
		}

		setFrameLengths(spect.frames, count);
	}

	/**
	 * Copies the editable state of a GUI frame into its native mirror.
	 *
	 * @param frame      GUI frame
	 * @param spectFrame native frame
	 */
	static void syncFrame(SpectFrameModel frame, SpectFrame spectFrame) {
		spectFrame.time = (float) frame.time;
		spectFrame.pitch = (float) frame.pitch;
		spectFrame.dx = (float) frame.dx;

		int nx = frame.nx;
		if (frame.spect_data == null)
			nx = 0;
		else if (nx > frame.spect_data.length)
			nx = frame.spect_data.length;
		if (nx < 0)
			nx = 0;
		spectFrame.nx = nx;

		// Rebuild the low marker bits, preserving any bits the GUI does not show.
		int markers = frame.primarkers & ~0xff;
		if (frame.markers != null) {
			for (int i = 0; i < frame.markers.length && i < 8; i++) {
				if (frame.markers[i])
					markers |= 1 << i;
			}
		}
		spectFrame.markers = (short) markers;
		spectFrame.amp_adjust = (short) frame.amp_adjust;
		spectFrame.length_adjust = frame.length_adjust;
		spectFrame.formants = frame.formants;
		spectFrame.peaks = frame.peaks;
		spectFrame.klaat_param = frame.klatt_param;
		spectFrame.spect = frame.spect_data;

		// A frame is a keyframe when its keyframe flag is set; interpolation
		// can give non-keyframes peak heights without making them keyframes.
		spectFrame.keyframe = frame.keyframe ? 1 : 0;
	}

	/**
	 * Returns the file name without its directory and extension, like
	 * wxFileName::GetName() in espeakedit.
	 */
	static String fileStem(File file) {
		String name = file.getName();
		int dot = name.lastIndexOf('.');
		if (dot > 0)
			name = name.substring(0, dot);
		return name;
	}

	public static boolean isKeyframe(Peak_t[] peaks) {
		if (peaks == null)
			return false;
		for (int i = 0; i < peaks.length && i < 9; i++) {
			if (peaks[i] != null && peaks[i].pkheight > 0)
				return true;
		}
		return false;
	}

	/**
	 * Recomputes frame lengths the same way espeakedit's
	 * {@code SpectSeq::SetFrameLengths()} does: keyframes get the time (plus any
	 * length adjustments) until the next keyframe, others get zero.
	 */
	static void setFrameLengths(SpectFrame[] frames, int numframes) {
		for (int frame = 0; frame < numframes; frame++) {
			if (frames[frame] == null)
				continue;
			if (frames[frame].keyframe != 0)
				frames[frame].length = getFrameLength(frames, numframes, frame,
						true);
			else
				frames[frame].length = 0;
		}
	}

	static float getFrameLength(SpectFrame[] frames, int numframes, int frame,
			boolean plus) {
		if (frame >= numframes - 1 || frames[frame] == null)
			return 0;
		float adjust = plus ? frames[frame].length_adjust : 0;
		int ix;
		for (ix = frame + 1; ix < numframes - 1; ix++) {
			if (frames[ix] != null && frames[ix].keyframe != 0)
				break;
			if (frames[ix] != null)
				adjust += frames[ix].length_adjust;
		}
		if (frames[ix] == null)
			return 0;
		return (frames[ix].time - frames[frame].time) * 1000.0f + adjust;
	}

	/**
	 * Returns the time from the given frame to the next keyframe in
	 * milliseconds, mirroring {@code SpectSeq::GetFrameLength()} in
	 * espeakedit.
	 *
	 * @param frames ordered frames, as currently displayed
	 * @param frame  index of the frame whose length is wanted
	 * @param plus   whether this frame's own length adjustment is included
	 * @return length in milliseconds, or zero for the last frame
	 */
	static float getFrameLength(ArrayList<SpectFrameModel> frames, int frame,
			boolean plus) {
		int numframes = frames.size();
		if (frame < 0 || frame >= numframes - 1)
			return 0;

		SpectFrameModel current = frames.get(frame);
		if (current == null)
			return 0;

		float adjust = plus ? current.length_adjust : 0;
		int ix;
		for (ix = frame + 1; ix < numframes - 1; ix++) {
			SpectFrameModel next = frames.get(ix);
			if (next != null && next.keyframe)
				break;
			if (next != null)
				adjust += next.length_adjust;
		}

		SpectFrameModel next = frames.get(ix);
		if (next == null)
			return 0;
		return (float) ((next.time - current.time) * 1000.0 + adjust);
	}
}
