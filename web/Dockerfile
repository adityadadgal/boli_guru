FROM node:22-alpine

WORKDIR /app

COPY web/server.mjs ./server.mjs
COPY web/public ./public
COPY app/src/main/res/drawable/img_boli_guru_teacher_1795849854286.jpg ./public/assets/teacher_avatar.jpg
COPY app/src/main/res/drawable/ic_boliguru_icon_1795849853964.jpg ./public/assets/app_icon.jpg
COPY app/src/main/res/drawable/img_story_banner_1795849855003.jpg ./public/assets/story_banner.jpg
COPY app/src/main/res/font/baloo_2.ttf ./public/fonts/baloo_2.ttf
COPY app/src/main/res/font/nunito.ttf ./public/fonts/nunito.ttf

ENV NODE_ENV=production
ENV PORT=3000

EXPOSE 3000

HEALTHCHECK --interval=10s --timeout=3s --start-period=5s --retries=3 \
  CMD wget -qO- http://127.0.0.1:3000/api/health || exit 1

CMD ["node", "server.mjs"]
