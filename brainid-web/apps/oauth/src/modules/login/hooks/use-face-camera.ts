import { useCallback, useEffect, useRef, useState } from 'react';

export type FaceCameraError =
  | 'unsupported'
  | 'insecure'
  | 'denied'
  | 'notFound'
  | 'failed';

export type FaceCameraStatus = 'idle' | 'starting' | 'streaming' | 'error';

export function useFaceCamera() {
  const videoRef = useRef<HTMLVideoElement>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const [status, setStatus] = useState<FaceCameraStatus>('idle');
  const [error, setError] = useState<FaceCameraError | null>(null);

  const releaseStream = useCallback(() => {
    streamRef.current?.getTracks().forEach((track) => track.stop());
    streamRef.current = null;
    if (videoRef.current) {
      videoRef.current.srcObject = null;
    }
  }, []);

  const stop = useCallback(() => {
    releaseStream();
    setStatus('idle');
  }, [releaseStream]);

  useEffect(
    () => () => {
      releaseStream();
    },
    [releaseStream]
  );

  const start = useCallback(async () => {
    setError(null);
    const host = window.location.hostname;
    if (!window.isSecureContext && host !== 'localhost' && host !== '127.0.0.1') {
      setStatus('error');
      setError('insecure');
      return;
    }
    if (!navigator.mediaDevices?.getUserMedia) {
      setStatus('error');
      setError('unsupported');
      return;
    }
    releaseStream();
    setStatus('starting');
    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: 'user' },
        audio: false
      });
      streamRef.current = stream;
      const video = videoRef.current;
      if (video) {
        video.srcObject = stream;
        await video.play().catch(() => undefined);
      }
      setStatus('streaming');
    } catch (cameraError) {
      releaseStream();
      setStatus('error');
      const name = cameraError instanceof DOMException ? cameraError.name : '';
      if (name === 'NotAllowedError' || name === 'SecurityError') {
        setError('denied');
      } else if (name === 'NotFoundError' || name === 'OverconstrainedError') {
        setError('notFound');
      } else {
        setError('failed');
      }
    }
  }, [releaseStream]);

  const grabFrame = useCallback((): string | null => {
    const video = videoRef.current;
    if (!video || !video.videoWidth || !video.videoHeight) {
      return null;
    }
    const canvas = document.createElement('canvas');
    const scale = Math.min(1, 720 / Math.max(video.videoWidth, video.videoHeight));
    canvas.width = Math.max(1, Math.round(video.videoWidth * scale));
    canvas.height = Math.max(1, Math.round(video.videoHeight * scale));
    const context = canvas.getContext('2d');
    if (!context) {
      return null;
    }
    context.drawImage(video, 0, 0, canvas.width, canvas.height);
    return canvas.toDataURL('image/jpeg', 0.9);
  }, []);

  return {
    videoRef,
    status,
    error,
    start,
    stop,
    grabFrame
  };
}