import React from 'react';
import { Composition } from 'remotion';
import { DapterShowreel } from './scenes/DapterShowreel';

export const RemotionRoot: React.FC = () => {
  return (
    <>
      <Composition
        id="DapterShowreel"
        component={DapterShowreel}
        durationInFrames={1680}
        fps={60}
        width={1080}
        height={1350}
      />
    </>
  );
};
