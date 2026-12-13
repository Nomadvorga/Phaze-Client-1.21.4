import {Config} from '@remotion/cli/config';

Config.setVideoImageFormat('jpeg');
Config.setJpegQuality(97);
Config.setConcurrency(4);
Config.setCrf(16);
Config.setAudioBitrate('320k');
Config.setColorSpace('bt709');
Config.setOverwriteOutput(true);
