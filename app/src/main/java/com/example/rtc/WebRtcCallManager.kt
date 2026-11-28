package com.example.rtc

import android.content.Context
import android.media.AudioManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack

interface CallSignalTransport {
  fun sendOffer(callId: String, isVideo: Boolean, sdp: String, sdpType: String)
  fun sendAnswer(callId: String, isVideo: Boolean, sdp: String, sdpType: String)
  fun sendIceCandidate(callId: String, isVideo: Boolean, candidate: String, sdpMid: String?, sdpMLineIndex: Int)
  fun onPeerConnected()
  fun onCallTerminatedByTransport()
}

class WebRtcCallManager(
  private val appContext: Context,
  private val transport: CallSignalTransport,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private var eglBase: EglBase? = null
  private var factory: PeerConnectionFactory? = null
  private var peerConnection: PeerConnection? = null
  private var audioSource: AudioSource? = null
  private var localAudioTrack: AudioTrack? = null
  private var videoSource: VideoSource? = null
  private var localVideoTrack: VideoTrack? = null
  private var remoteVideoTrack: VideoTrack? = null
  private var videoCapturer: CameraVideoCapturer? = null
  private var surfaceTextureHelper: SurfaceTextureHelper? = null

  private var localRenderer: SurfaceViewRenderer? = null
  private var remoteRenderer: SurfaceViewRenderer? = null

  private var activeCallId: String? = null
  private var activeIsVideo: Boolean = false
  private var hasRemoteDescription = false
  private val pendingRemoteIce = mutableListOf<IceCandidate>()
  private var pendingOfferSdp: SessionDescription? = null

  fun getEglContext(): EglBase.Context {
    if (eglBase == null) {
      eglBase = EglBase.create()
    }
    return eglBase!!.eglBaseContext
  }

  private fun ensureFactory() {
    if (factory != null) return
    val egl = getEglContext()
    PeerConnectionFactory.initialize(
      PeerConnectionFactory.InitializationOptions.builder(appContext)
        .setEnableInternalTracer(false)
        .createInitializationOptions(),
    )
    factory = PeerConnectionFactory.builder()
      .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl, true, true))
      .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl))
      .createPeerConnectionFactory()
  }

  fun attachRenderers(local: SurfaceViewRenderer?, remote: SurfaceViewRenderer?) {
    localRenderer = local
    remoteRenderer = remote
    local?.let { renderer ->
      localVideoTrack?.addSink(renderer)
    }
    remote?.let { renderer ->
      remoteVideoTrack?.addSink(renderer)
    }
  }

  fun detachRenderers() {
    localRenderer?.let { r -> runCatching { localVideoTrack?.removeSink(r) } }
    remoteRenderer?.let { r -> runCatching { remoteVideoTrack?.removeSink(r) } }
    localRenderer = null
    remoteRenderer = null
  }

  fun startOutgoingCall(callId: String, isVideo: Boolean) {
    cleanupSession()
    activeCallId = callId
    activeIsVideo = isVideo
    configureAudio(speakerOn = isVideo)
    createPeerConnection(callId, isVideo)

    val constraints = MediaConstraints().apply {
      mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
      mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
    }
    peerConnection?.createOffer(
      object : SimpleSdpObserver() {
        override fun onCreateSuccess(sdp: SessionDescription?) {
          sdp ?: return
          peerConnection?.setLocalDescription(SimpleSdpObserver(), sdp)
          transport.sendOffer(callId, isVideo, sdp.description, sdp.type.canonicalForm())
        }
      },
      constraints,
    )
  }

  fun storeIncomingOffer(callId: String, isVideo: Boolean, sdpText: String, sdpType: String) {
    activeCallId = callId
    activeIsVideo = isVideo
    hasRemoteDescription = false
    pendingRemoteIce.clear()
    val type = SessionDescription.Type.fromCanonicalForm(sdpType)
    pendingOfferSdp = SessionDescription(type, sdpText)
  }

  fun acceptIncomingCall() {
    val callId = activeCallId ?: return
    val offer = pendingOfferSdp ?: return
    pendingOfferSdp = null

    configureAudio(speakerOn = activeIsVideo)
    createPeerConnection(callId, activeIsVideo)

    peerConnection?.setRemoteDescription(
      object : SimpleSdpObserver() {
        override fun onSetSuccess() {
          hasRemoteDescription = true
          flushPendingIce()
          val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (activeIsVideo) "true" else "false"))
          }
          peerConnection?.createAnswer(
            object : SimpleSdpObserver() {
              override fun onCreateSuccess(answer: SessionDescription?) {
                answer ?: return
                peerConnection?.setLocalDescription(SimpleSdpObserver(), answer)
                transport.sendAnswer(callId, activeIsVideo, answer.description, answer.type.canonicalForm())
              }
            },
            constraints,
          )
        }
      },
      offer,
    )
  }

  fun onRemoteAnswer(sdpText: String, sdpType: String) {
    val type = SessionDescription.Type.fromCanonicalForm(sdpType)
    val answer = SessionDescription(type, sdpText)
    peerConnection?.setRemoteDescription(
      object : SimpleSdpObserver() {
        override fun onSetSuccess() {
          hasRemoteDescription = true
          flushPendingIce()
        }
      },
      answer,
    )
  }

  fun onRemoteIceCandidate(candidate: String, sdpMid: String?, sdpMLineIndex: Int) {
    val ice = IceCandidate(sdpMid ?: "0", sdpMLineIndex, candidate)
    if (hasRemoteDescription && peerConnection != null) {
      peerConnection?.addIceCandidate(ice)
    } else {
      pendingRemoteIce.add(ice)
    }
  }

  fun setMicMuted(muted: Boolean) {
    localAudioTrack?.setEnabled(!muted)
  }

  fun setCameraEnabled(enabled: Boolean) {
    localVideoTrack?.setEnabled(enabled)
  }

  fun setSpeakerEnabled(enabled: Boolean) {
    val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    audioManager.isSpeakerphoneOn = enabled
  }

  fun switchCamera() {
    videoCapturer?.switchCamera(null)
  }

  fun endCall() {
    cleanupSession()
    restoreAudio()
  }

  private fun flushPendingIce() {
    val pc = peerConnection ?: return
    pendingRemoteIce.forEach { pc.addIceCandidate(it) }
    pendingRemoteIce.clear()
  }

  private fun createPeerConnection(callId: String, isVideo: Boolean) {
    ensureFactory()
    val f = factory ?: return

    val iceServers = listOf(
      PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
      PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
    )
    val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
      sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
      continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
    }

    peerConnection = f.createPeerConnection(
      rtcConfig,
      object : PeerConnection.Observer {
        override fun onSignalingChange(state: PeerConnection.SignalingState?) {}

        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
          when (state) {
            PeerConnection.IceConnectionState.CONNECTED,
            PeerConnection.IceConnectionState.COMPLETED,
            -> scope.launch { transport.onPeerConnected() }
            PeerConnection.IceConnectionState.FAILED,
            PeerConnection.IceConnectionState.CLOSED,
            -> scope.launch { transport.onCallTerminatedByTransport() }
            else -> Unit
          }
        }

        override fun onIceConnectionReceivingChange(receiving: Boolean) {}
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}

        override fun onIceCandidate(candidate: IceCandidate?) {
          candidate ?: return
          transport.sendIceCandidate(
            callId = callId,
            isVideo = isVideo,
            candidate = candidate.sdp,
            sdpMid = candidate.sdpMid,
            sdpMLineIndex = candidate.sdpMLineIndex,
          )
        }

        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
        override fun onAddStream(stream: MediaStream?) {}
        override fun onRemoveStream(stream: MediaStream?) {}
        override fun onDataChannel(dc: org.webrtc.DataChannel?) {}
        override fun onRenegotiationNeeded() {}
        override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {}

        override fun onTrack(transceiver: RtpTransceiver?) {
          val track = transceiver?.receiver?.track()
          if (track is VideoTrack) {
            scope.launch {
              remoteVideoTrack = track
              remoteRenderer?.let { track.addSink(it) }
            }
          }
        }
      },
    )

    val audioConstraints = MediaConstraints()
    audioSource = f.createAudioSource(audioConstraints)
    localAudioTrack = f.createAudioTrack("SHAN_AUDIO_0", audioSource).apply {
      setEnabled(true)
    }
    peerConnection?.addTrack(localAudioTrack, listOf("SHAN_STREAM"))

    if (isVideo) {
      val capturer = createCameraCapturer()
      if (capturer != null) {
        videoCapturer = capturer
        surfaceTextureHelper = SurfaceTextureHelper.create("ShanCap", getEglContext())
        videoSource = f.createVideoSource(capturer.isScreencast)
        capturer.initialize(surfaceTextureHelper, appContext, videoSource!!.capturerObserver)
        runCatching { capturer.startCapture(720, 1280, 30) }
        localVideoTrack = f.createVideoTrack("SHAN_VIDEO_0", videoSource).apply {
          setEnabled(true)
        }
        peerConnection?.addTrack(localVideoTrack, listOf("SHAN_STREAM"))
        localRenderer?.let { localVideoTrack?.addSink(it) }
      }
    }
  }

  private fun createCameraCapturer(): CameraVideoCapturer? {
    val enumerator = Camera2Enumerator(appContext)
    val devices = enumerator.deviceNames
    val front = devices.firstOrNull { enumerator.isFrontFacing(it) }
    val selected = front ?: devices.firstOrNull() ?: return null
    return enumerator.createCapturer(selected, null)
  }

  private fun configureAudio(speakerOn: Boolean) {
    val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
    audioManager.isSpeakerphoneOn = speakerOn
  }

  private fun restoreAudio() {
    val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    audioManager.isSpeakerphoneOn = false
    audioManager.mode = AudioManager.MODE_NORMAL
  }

  private fun cleanupSession() {
    detachRenderers()
    runCatching { videoCapturer?.stopCapture() }
    runCatching { videoCapturer?.dispose() }
    videoCapturer = null
    runCatching { surfaceTextureHelper?.dispose() }
    surfaceTextureHelper = null
    runCatching { localVideoTrack?.dispose() }
    localVideoTrack = null
    runCatching { videoSource?.dispose() }
    videoSource = null
    remoteVideoTrack = null
    runCatching { localAudioTrack?.dispose() }
    localAudioTrack = null
    runCatching { audioSource?.dispose() }
    audioSource = null
    runCatching { peerConnection?.close() }
    runCatching { peerConnection?.dispose() }
    peerConnection = null
    pendingRemoteIce.clear()
    pendingOfferSdp = null
    hasRemoteDescription = false
    activeCallId = null
  }

  fun release() {
    cleanupSession()
    restoreAudio()
    runCatching { factory?.dispose() }
    factory = null
    runCatching { eglBase?.release() }
    eglBase = null
  }

  private open class SimpleSdpObserver : SdpObserver {
    override fun onCreateSuccess(sdp: SessionDescription?) {}
    override fun onSetSuccess() {}
    override fun onCreateFailure(error: String?) {}
    override fun onSetFailure(error: String?) {}
  }
}
