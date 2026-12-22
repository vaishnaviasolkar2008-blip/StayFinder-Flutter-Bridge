import 'dart:io';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

void main() {
  runApp(const StayFinderBridgeApp());
}

class StayFinderBridgeApp extends StatelessWidget {
  const StayFinderBridgeApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'StayFinder Khamgaon',
      theme: ThemeData.dark(),
      home: const CameraBridgeScreen(),
    );
  }
}

class CameraBridgeScreen extends StatefulWidget {
  const CameraBridgeScreen({super.key});

  @override
  State<CameraBridgeScreen> createState() => _CameraBridgeScreenState();
}

class _CameraBridgeScreenState extends State<CameraBridgeScreen> {
  static const MethodChannel _cameraChannel =
      MethodChannel('com.stayfinder.khamgaon/camera');

  String? _photoPath;
  String _status = 'Open Camera दाबून फोटो घ्या.';

  Future<void> _openNativeCamera() async {
    try {
      final String? path = await _cameraChannel.invokeMethod<String>('openCamera');
      setState(() {
        _photoPath = path;
        _status = path != null
            ? 'Photo saved: $path'
            : 'कॅमेरा रद्द केला किंवा परमिशन मिळाली नाही.';
      });
    } on PlatformException catch (e) {
      setState(() {
        _status = 'Bridge error: ${e.message}';
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final hasFile = _photoPath != null && File(_photoPath!).existsSync();
    return Scaffold(
      appBar: AppBar(title: const Text('StayFinder Khamgaon')),
      body: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Container(
              height: 260,
              width: double.infinity,
              decoration: BoxDecoration(
                color: Colors.black26,
                borderRadius: BorderRadius.circular(12),
              ),
              child: hasFile
                  ? Image.file(File(_photoPath!), fit: BoxFit.cover)
                  : const Center(child: Text('No Live Photo')),
            ),
            const SizedBox(height: 12),
            Text(_status, textAlign: TextAlign.center),
            const SizedBox(height: 16),
            ElevatedButton.icon(
              onPressed: _openNativeCamera,
              icon: const Icon(Icons.camera_alt),
              label: const Text('Open Camera'),
            ),
          ],
        ),
      ),
    );
  }
}
