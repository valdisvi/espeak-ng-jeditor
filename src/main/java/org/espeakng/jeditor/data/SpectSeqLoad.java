package org.espeakng.jeditor.data;

import java.io.File;
import java.util.ArrayList;

import javax.swing.JScrollPane;

import org.espeakng.jeditor.gui.MainWindow;
/**
 * This class is used to load phoneme into program and add it to and ArrayList
 */
public class SpectSeqLoad {	
	private static ArrayList <SpectSeqModel> phonemeList;
	/**
	 * Creates new SpectSeqModel object passing to constructor given file and adds it to and ArrayList
	 * @param file - file to be opened loaded
	 * @param mainW - Main Window
	 */
	public static void openSpectSeq(File file, MainWindow mainW){

		SpectSeqModel newPhoneme=new SpectSeqModel(file);
		phonemeList.add(newPhoneme);
	}
	/**
	 * Initializing ArrayList of phonemes
	 */
	public static void initSpectSeqList(){
		phonemeList=new ArrayList<SpectSeqModel>();
	}
	/**
	 * Method used to get SpectSeqModel object, that is being represented by passed jPanel
	 * @param jPanel representing SpectSeqModel
	 * @return SpectSeqModel that is being represented by given jPanel
	 */
	public static SpectSeqModel getSelectedSpectSeq(JScrollPane jPanel){
		for(SpectSeqModel phoneme: phonemeList){
			if(phoneme.getSpectDisplay().getScrollPane().equals(jPanel)){
				return phoneme;
			}
		}
		return null;
	}
	/**
	 * Loads the first frame of the sequence displayed in the given scroll pane.
	 * @param jScrollPane whose frame is to be loaded
	 */
	public static void loadFirstFrame(JScrollPane jScrollPane){
		for(SpectSeqModel phoneme: phonemeList){
			if(phoneme.getSpectDisplay().getScrollPane().equals(jScrollPane)){
				phoneme.loadFirstFrame();
				break;
			}

		}
	}

	/**
	 * Zooming in using jScrollPane object as argument
	 * @param jScrollPane to be zoomed in
	 */
	public static void zoomIn(JScrollPane jScrollPane){
		for(SpectSeqModel phoneme: phonemeList){
			if(phoneme.getSpectDisplay().getScrollPane().equals(jScrollPane))
				phoneme.doZoomIn();
		}
	}
	/**
	 * Zooming out using jScrollPane object as argument
	 * @param jScrollPane to be zoomed out
	 */
	public static void zoomOut(JScrollPane jScrollPane){
		for(SpectSeqModel phoneme: phonemeList){
			if(phoneme.getSpectDisplay().getScrollPane().equals(jScrollPane))
				phoneme.doZoomOut();
		}
	}

}
