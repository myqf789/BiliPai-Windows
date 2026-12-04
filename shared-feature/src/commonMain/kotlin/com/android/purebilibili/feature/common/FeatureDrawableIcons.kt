package com.android.purebilibili.feature.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

object FeatureDrawableIcons {
    val bp_nav_community_filled_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "bp_nav_community_filled_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M6,3H18C20.2,3 21,3.8 21,6V15C21,17.2 20.2,18 18,18H9L3,22V6C3,3.8 3.8,3 6,3ZM7,7V8.5H17V7ZM7,11V12.5H15V11Z").toNodes(),
                pathFillType = PathFillType.EvenOdd,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val bp_nav_favorite_filled_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "bp_nav_favorite_filled_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M12,21C10.4,19.7 3,14.1 2.3,9.3C1.7,5.5 4.1,3 7.2,3C9.2,3 10.9,4.1 12,5.7C13.1,4.1 14.8,3 16.8,3C19.9,3 22.3,5.5 21.7,9.3C21,14.1 13.6,19.7 12,21Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val bp_nav_folder_filled_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "bp_nav_folder_filled_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M5,4H9L11.5,6H19C21,6 22,7 22,9V18C22,20 21,21 19,21H5C3,21 2,20 2,18V7C2,5 3,4 5,4Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val bp_nav_history_outline_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "bp_nav_history_outline_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M200,255C265,175 365,130 480,130C673,130 830,287 830,480C830,673 673,830 480,830C303,830 156,698 132,526M120,170L120,400L350,400M480,280L480,480L620,620").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 60f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }
    val bp_nav_home_outline_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "bp_nav_home_outline_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M200,400L480,190L760,400L760,800L570,800L570,570L390,570L390,800L200,800Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 60f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }
    val bp_nav_music_filled_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "bp_nav_music_filled_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M8,5L21,2V16.5C21,18.4 19.4,20 17.4,20C15.4,20 14,18.8 14,17.2C14,15.5 15.6,14 17.6,14C18.2,14 18.7,14.1 19.2,14.3V6L9.8,8.2V19.1C9.8,21 8.2,22.5 6.2,22.5C4.2,22.5 2.8,21.3 2.8,19.7C2.8,18 4.4,16.5 6.4,16.5C7,16.5 7.5,16.6 8,16.8Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val bp_nav_notes_filled_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "bp_nav_notes_filled_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M6,2H18C20,2 21,3 21,5V19C21,21 20,22 18,22H6C4,22 3,21 3,19V5C3,3 4,2 6,2ZM7,7V8.5H17V7ZM7,11V12.5H17V11ZM7,15V16.5H14V15Z").toNodes(),
                pathFillType = PathFillType.EvenOdd,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val bp_nav_palette_filled_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "bp_nav_palette_filled_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M12,2C6.5,2 2,6.5 2,12C2,17.5 6.5,22 12,22C14,22 15,21 15,19.5C15,18.5 14,18 14,17C14,16.4 14.5,16 15,16H17C20,16 22,14 22,11C22,6 17.5,2 12,2ZM6.5,10A1.5,1.5 0,1 0,6.5 13A1.5,1.5 0,1 0,6.5 10ZM9,5.5A1.5,1.5 0,1 0,9 8.5A1.5,1.5 0,1 0,9 5.5ZM14,5.5A1.5,1.5 0,1 0,14 8.5A1.5,1.5 0,1 0,14 5.5ZM18,9A1.5,1.5 0,1 0,18 12A1.5,1.5 0,1 0,18 9Z").toNodes(),
                pathFillType = PathFillType.EvenOdd,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val bp_nav_store_filled_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "bp_nav_store_filled_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M4,3H20L22,9C22,10.5 21,11.5 19.5,11.5C18.5,11.5 17.6,11 17,10.2C16.4,11 15.5,11.5 14.5,11.5C13.5,11.5 12.6,11 12,10.2C11.4,11 10.5,11.5 9.5,11.5C8.5,11.5 7.6,11 7,10.2C6.4,11 5.5,11.5 4.5,11.5C3,11.5 2,10.5 2,9ZM4,13H20V21H4ZM9,15V21H15V15Z").toNodes(),
                pathFillType = PathFillType.EvenOdd,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ic_dynamic_comment_bubble_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ic_dynamic_comment_bubble_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M5.19,15.8A8.9,7.3 0,1 1,8.3 17.86C6.8,18.8 5.0,19.5 3.3,19.6C4.1,18.4 4.7,17.1 5.19,15.8Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }
    val ic_home_nav_live_filled: ImageVector by lazy {
        ImageVector.Builder(
            name = "ic_home_nav_live_filled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M4,5H14A3,3 0,0 1,17 8V9.5L21.22,6.69A0.5,0.5 0,0 1,22 7.1V16.9A0.5,0.5 0,0 1,21.22 17.31L17,14.5V16A3,3 0,0 1,14 19H4A3,3 0,0 1,1 16V8A3,3 0,0 1,4 5Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ic_home_nav_profile_filled: ImageVector by lazy {
        ImageVector.Builder(
            name = "ic_home_nav_profile_filled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M12,2.5A9.5,9.5 0,1 1,2.5 12A9.5,9.5 0,0 1,12 2.5ZM12,6.5A3.2,3.2 0,1 0,12 12.9A3.2,3.2 0,0 0,12 6.5ZM6.6,19.1C7.4,15.8 9.2,14.2 12,14.2C14.8,14.2 16.6,15.8 17.4,19.1C15.9,20.3 14.1,21 12,21C9.9,21 8.1,20.3 6.6,19.1Z").toNodes(),
                pathFillType = PathFillType.EvenOdd,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ic_home_nav_story_filled: ImageVector by lazy {
        ImageVector.Builder(
            name = "ic_home_nav_story_filled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M5,3H19A2,2 0,0 1,21 5V19A2,2 0,0 1,19 21H5A2,2 0,0 1,3 19V5A2,2 0,0 1,5 3ZM9.5,8.4L16,12L9.5,15.6Z").toNodes(),
                pathFillType = PathFillType.EvenOdd,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ic_settings_nearby_handoff_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ic_settings_nearby_handoff_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M8,13 L8,5 Q8,3 10,3 L19,3 Q21,3 21,5 L21,17 Q21,19 19,19 L15,19 M4,10 L10,10 Q11,10 11,11 L11,20 Q11,21 10,21 L4,21 Q3,21 3,20 L3,11 Q3,10 4,10 M13,10 L18,10 M16,8 L18,10 L16,12").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }
    val ms_grid_view_fill_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ms_grid_view_fill_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M120,440L120,120L440,120L440,440L120,440ZM120,840L120,520L440,520L440,840L120,840ZM520,440L520,120L840,120L840,440L520,440ZM520,840L520,520L840,520L840,840L520,840Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ms_history_fill_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ms_history_fill_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M480,840Q342,840 239.5,748.5Q137,657 122,520L204,520Q218,624 296.5,692Q375,760 480,760Q597,760 678.5,678.5Q760,597 760,480Q760,363 678.5,281.5Q597,200 480,200Q411,200 351,232Q291,264 250,320L360,320L360,400L120,400L120,160L200,160L200,254Q251,190 324.5,155Q398,120 480,120Q555,120 620.5,148.5Q686,177 734.5,225.5Q783,274 811.5,339.5Q840,405 840,480Q840,555 811.5,620.5Q783,686 734.5,734.5Q686,783 620.5,811.5Q555,840 480,840ZM592,648L440,496L440,280L520,280L520,464L648,592L592,648Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ms_home_fill_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ms_home_fill_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M160,840L160,360L480,120L800,360L800,840L560,840L560,560L400,560L400,840L160,840Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ms_palette_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ms_palette_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M480,880Q398,880 325,848.5Q252,817 197.5,762.5Q143,708 111.5,635Q80,562 80,480Q80,397 112.5,324Q145,251 200.5,197Q256,143 330,111.5Q404,80 488,80Q568,80 639,107.5Q710,135 763.5,183.5Q817,232 848.5,298.5Q880,365 880,442Q880,557 810,618.5Q740,680 640,680L566,680Q557,680 553.5,685Q550,690 550,696Q550,708 565,730.5Q580,753 580,782Q580,832 552.5,856Q525,880 480,880ZM480,480Q480,480 480,480Q480,480 480,480Q480,480 480,480Q480,480 480,480Q480,480 480,480Q480,480 480,480Q480,480 480,480Q480,480 480,480L480,480Q480,480 480,480Q480,480 480,480Q480,480 480,480Q480,480 480,480Q480,480 480,480Q480,480 480,480ZM260,520Q286,520 303,503Q320,486 320,460Q320,434 303,417Q286,400 260,400Q234,400 217,417Q200,434 200,460Q200,486 217,503Q234,520 260,520ZM380,360Q406,360 423,343Q440,326 440,300Q440,274 423,257Q406,240 380,240Q354,240 337,257Q320,274 320,300Q320,326 337,343Q354,360 380,360ZM580,360Q606,360 623,343Q640,326 640,300Q640,274 623,257Q606,240 580,240Q554,240 537,257Q520,274 520,300Q520,326 537,343Q554,360 580,360ZM700,520Q726,520 743,503Q760,486 760,460Q760,434 743,417Q726,400 700,400Q674,400 657,417Q640,434 640,460Q640,486 657,503Q674,520 700,520ZM480,800Q489,800 494.5,795Q500,790 500,782Q500,768 485,749Q470,730 470,692Q470,650 499,625Q528,600 570,600L640,600Q706,600 753,561.5Q800,523 800,442Q800,321 707.5,240.5Q615,160 488,160Q352,160 256,253Q160,346 160,480Q160,613 253.5,706.5Q347,800 480,800Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ms_person_fill_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ms_person_fill_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M480,480Q414,480 367,433Q320,386 320,320Q320,254 367,207Q414,160 480,160Q546,160 593,207Q640,254 640,320Q640,386 593,433Q546,480 480,480ZM160,800L160,688Q160,654 177.5,625.5Q195,597 224,582Q286,551 350,535.5Q414,520 480,520Q546,520 610,535.5Q674,551 736,582Q765,597 782.5,625.5Q800,654 800,688L800,800L160,800Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ms_photo_library_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ms_photo_library_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M360,560L760,560L622,380L530,500L468,420L360,560ZM320,720Q287,720 263.5,696.5Q240,673 240,640L240,160Q240,127 263.5,103.5Q287,80 320,80L800,80Q833,80 856.5,103.5Q880,127 880,160L880,640Q880,673 856.5,696.5Q833,720 800,720L320,720ZM320,640L800,640Q800,640 800,640Q800,640 800,640L800,160Q800,160 800,160Q800,160 800,160L320,160Q320,160 320,160Q320,160 320,160L320,640Q320,640 320,640Q320,640 320,640ZM160,880Q127,880 103.5,856.5Q80,833 80,800L80,240L160,240L160,800Q160,800 160,800Q160,800 160,800L720,800L720,880L160,880ZM320,160L320,160Q320,160 320,160Q320,160 320,160L320,640Q320,640 320,640Q320,640 320,640L320,640Q320,640 320,640Q320,640 320,640L320,160Q320,160 320,160Q320,160 320,160Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ms_rss_feed_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ms_rss_feed_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M200,840Q167,840 143.5,816.5Q120,793 120,760Q120,727 143.5,703.5Q167,680 200,680Q233,680 256.5,703.5Q280,727 280,760Q280,793 256.5,816.5Q233,840 200,840ZM680,840Q680,723 636,621.5Q592,520 516,444Q440,368 338.5,324Q237,280 120,280L120,160Q262,160 385,213Q508,266 601,359Q694,452 747,575Q800,698 800,840L680,840ZM440,840Q440,773 415,715.5Q390,658 346,614Q302,570 244.5,545Q187,520 120,520L120,400Q212,400 291.5,434.5Q371,469 431,529Q491,589 525.5,668.5Q560,748 560,840L440,840Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ms_tag_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ms_tag_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M240,800L280,640L120,640L140,560L300,560L340,400L180,400L200,320L360,320L400,160L480,160L440,320L600,320L640,160L720,160L680,320L840,320L820,400L660,400L620,560L780,560L760,640L600,640L560,800L480,800L520,640L360,640L320,800L240,800ZM380,560L540,560L580,400L420,400L380,560Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ms_trending_up_fill_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ms_trending_up_fill_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M136,720L80,664L376,366L536,526L744,320L640,320L640,240L880,240L880,480L800,480L800,376L536,640L376,480L136,720Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ms_watch_later_fill_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ms_watch_later_fill_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M612,668L668,612L520,464L520,280L440,280L440,496L612,668ZM480,880Q397,880 324,848.5Q251,817 197,763Q143,709 111.5,636Q80,563 80,480Q80,397 111.5,324Q143,251 197,197Q251,143 324,111.5Q397,80 480,80Q563,80 636,111.5Q709,143 763,197Q817,251 848.5,324Q880,397 880,480Q880,563 848.5,636Q817,709 763,763Q709,817 636,848.5Q563,880 480,880Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ph_images_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ph_images_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 256f,
            viewportHeight = 256f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M216,40H72A16,16,0,0,0,56,56V72H40A16,16,0,0,0,24,88V200a16,16,0,0,0,16,16H184a16,16,0,0,0,16-16V184h16a16,16,0,0,0,16-16V56A16,16,0,0,0,216,40ZM72,56H216v62.75l-10.07-10.06a16,16,0,0,0-22.63,0l-20,20-44-44a16,16,0,0,0-22.62,0L72,109.37ZM184,200H40V88H56v80a16,16,0,0,0,16,16H184Zm32-32H72V132l36-36,49.66,49.66a8,8,0,0,0,11.31,0L194.63,120,216,141.38V168ZM160,84a12,12,0,1,1,12,12A12,12,0,0,1,160,84Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ph_palette_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ph_palette_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 256f,
            viewportHeight = 256f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M200.77,53.89A103.27,103.27,0,0,0,128,24h-1.07A104,104,0,0,0,24,128c0,43,26.58,79.06,69.36,94.17A32,32,0,0,0,136,192a16,16,0,0,1,16-16h46.21a31.81,31.81,0,0,0,31.2-24.88,104.43,104.43,0,0,0,2.59-24A103.28,103.28,0,0,0,200.77,53.89Zm13,93.71A15.89,15.89,0,0,1,198.21,160H152a32,32,0,0,0-32,32,16,16,0,0,1-21.31,15.07C62.49,194.3,40,164,40,128a88,88,0,0,1,87.09-88h.9a88.35,88.35,0,0,1,88,87.25A88.86,88.86,0,0,1,213.81,147.6ZM140,76a12,12,0,1,1-12-12A12,12,0,0,1,140,76ZM96,100A12,12,0,1,1,84,88,12,12,0,0,1,96,100Zm0,56a12,12,0,1,1-12-12A12,12,0,0,1,96,156Zm88-56a12,12,0,1,1-12-12A12,12,0,0,1,184,100Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null,
                strokeLineWidth = 0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
    val ic_settings_nearby_handoff_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ic_settings_nearby_handoff_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M8,13 L8,5 Q8,3 10,3 L19,3 Q21,3 21,5 L21,17 Q21,19 19,19 L15,19 M4,10 L10,10 Q11,10 11,11 L11,20 Q11,21 10,21 L4,21 Q3,21 3,20 L3,11 Q3,10 4,10 M13,10 L18,10 M16,8 L18,10 L16,12").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }
    val ic_dynamic_comment_bubble_24: ImageVector by lazy {
        ImageVector.Builder(
            name = "ic_dynamic_comment_bubble_24",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString("M5.19,15.8A8.9,7.3 0,1 1,8.3 17.86C6.8,18.8 5.0,19.5 3.3,19.6C4.1,18.4 4.7,17.1 5.19,15.8Z").toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }
}
