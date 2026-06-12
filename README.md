# Turkish Sign Language Translation Mobile Application

## Project Description

This project is an Android-based mobile application developed as a graduation project. The application aims to recognize Turkish Sign Language (TİD) gestures using computer vision and deep learning techniques.

The system captures hand movements through the device camera, extracts hand landmarks using MediaPipe, and classifies sign language gestures with an LSTM-based neural network model.

## Features

* Real-time sign language recognition using camera input
* MediaPipe hand landmark extraction
* LSTM-based gesture classification
* Android mobile application developed with Kotlin
* TensorFlow Lite model integration
* Support for multiple Turkish Sign Language words

## Technologies Used

* Kotlin
* Android Studio
* MediaPipe
* TensorFlow / TensorFlow Lite
* Python
* OpenCV
* NumPy
* LSTM Neural Networks

## System Workflow

1. Camera captures hand gestures.
2. MediaPipe extracts hand landmarks.
3. Landmark sequences are normalized.
4. The trained LSTM model predicts the gesture.
5. The predicted word is displayed on the screen.

## Future Improvements

* Support for a larger vocabulary
* Full sentence recognition
* Body and pose landmark integration
* Improved model accuracy with larger datasets

## Authors

Elif Sena Karadağ and Project Team

## License

This project was developed for educational and research purposes.
