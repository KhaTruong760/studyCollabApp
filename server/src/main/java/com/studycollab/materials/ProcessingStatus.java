package com.studycollab.materials;

/** How far the background worker is with an uploaded file. */
public enum ProcessingStatus {

	/** Waiting for the worker, or being worked on. */
	PROCESSING,

	/** The page count and thumbnail are filled in. */
	READY,

	/** The worker could not read the file. */
	FAILED

}
