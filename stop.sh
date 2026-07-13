#!/bin/bash
# 停止: 起動中の全サービスを停止する
cd "$(dirname "$0")"
npm run dev:sagemaker:stop
