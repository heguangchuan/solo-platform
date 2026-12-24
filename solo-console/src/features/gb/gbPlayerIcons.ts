import { defineComponent, h } from 'vue'
import {
  Aim as AimIcon,
  Camera as CameraIcon,
  Check as CheckIcon,
  CircleClose as CircleCloseIcon,
  CirclePlus as CirclePlusIcon,
  Collection as CollectionIcon,
  Connection as ConnectionIcon,
  Crop as CropIcon,
  Delete as DeleteIcon,
  Download as DownloadIcon,
  FullScreen as FullScreenIcon,
  Search as SearchIcon,
  Guide as GuideIcon,
  InfoFilled as InfoFilledIcon,
  Mute as MuteIcon,
  Plus as PlusIcon,
  Rank as RankIcon,
  RefreshRight as RefreshRightIcon,
  Star as StarIcon,
  VideoCamera as VideoCameraIcon,
  VideoPause as VideoPauseIcon,
  VideoPlay as VideoPlayIcon,
  ZoomIn as ZoomInIcon,
  ZoomOut as ZoomOutIcon,
} from '@element-plus/icons-vue'

/**
 * 播放器图标适配层：优先使用 Element Plus 图标；
 * Element Plus 没有对应图标的（音量开、方块停止）用内联 SVG 自行实现。
 * 导出名与 solo 播放器保持一致，组件模板无需改动。
 */
const svgIcon = (children: ReturnType<typeof h>[]) =>
  defineComponent({
    name: 'GbSvgIcon',
    setup() {
      return () =>
        h(
          'svg',
          {
            viewBox: '0 0 24 24',
            fill: 'none',
            stroke: 'currentColor',
            'stroke-width': 2,
            'stroke-linecap': 'round',
            'stroke-linejoin': 'round',
          },
          children,
        )
    },
  })

export const Play = VideoPlayIcon
export const Pause = VideoPauseIcon
export const VolumeX = MuteIcon
export const Volume2 = svgIcon([
  h('path', { d: 'M11 5 6 9H2v6h4l5 4V5z' }),
  h('path', { d: 'M15.54 8.46a5 5 0 0 1 0 7.07' }),
  h('path', { d: 'M19.07 4.93a10 10 0 0 1 0 14.14' }),
])
export const ZoomIn = ZoomInIcon
export const ZoomOut = ZoomOutIcon
export const Focus = AimIcon
export const Camera = CameraIcon
export const Check = CheckIcon
export const Video = VideoCameraIcon
export const CircleStop = CircleCloseIcon
export const Maximize = FullScreenIcon
export const RotateCw = RefreshRightIcon
export const Info = InfoFilledIcon
export const Layers = CollectionIcon
export const Wifi = ConnectionIcon
export const Move = RankIcon
export const Bookmark = StarIcon
export const BookmarkPlus = CirclePlusIcon
export const Crosshair = AimIcon
export const Trash2 = DeleteIcon
export const Route = GuideIcon
export const Plus = PlusIcon
export const Square = svgIcon([h('rect', { x: 4, y: 4, width: 16, height: 16, rx: 1 })])
export const BoxSelect = CropIcon
export const BoxSelectMinus = svgIcon([
  h('path', { d: 'M6 2v14a2 2 0 0 0 2 2h14' }),
  h('path', { d: 'M18 22V8a2 2 0 0 0-2-2H2' }),
  h('line', { x1: 8, y1: 12, x2: 16, y2: 12 }),
])

/* 回放弹窗复用图标 */
export const Download = DownloadIcon
export const Search = SearchIcon
export const RefreshCw = RefreshRightIcon
export const Maximize2 = FullScreenIcon
export const Network = ConnectionIcon
