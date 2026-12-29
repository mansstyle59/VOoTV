/* TVO mobile — iPhone & téléphone Android.
   Même logique que l'appli TV : profils, add-ons compatibles Stremio, Ma liste, reprise de lecture. */
(() => {
  "use strict";
  // Générateur de QR code (qrcode-generator 1.4.4, Kazuhiko Arase, licence MIT), intégré pour les mises à jour en direct.
  const QR = (function () {
  var module = undefined, define = undefined, exports = undefined;
//---------------------------------------------------------------------
//
// QR Code Generator for JavaScript
//
// Copyright (c) 2009 Kazuhiko Arase
//
// URL: http://www.d-project.com/
//
// Licensed under the MIT license:
//  http://www.opensource.org/licenses/mit-license.php
//
// The word 'QR Code' is registered trademark of
// DENSO WAVE INCORPORATED
//  http://www.denso-wave.com/qrcode/faqpatent-e.html
//
//---------------------------------------------------------------------

var qrcode = function() {

  //---------------------------------------------------------------------
  // qrcode
  //---------------------------------------------------------------------

  /**
   * qrcode
   * @param typeNumber 1 to 40
   * @param errorCorrectionLevel 'L','M','Q','H'
   */
  var qrcode = function(typeNumber, errorCorrectionLevel) {

    var PAD0 = 0xEC;
    var PAD1 = 0x11;

    var _typeNumber = typeNumber;
    var _errorCorrectionLevel = QRErrorCorrectionLevel[errorCorrectionLevel];
    var _modules = null;
    var _moduleCount = 0;
    var _dataCache = null;
    var _dataList = [];

    var _this = {};

    var makeImpl = function(test, maskPattern) {

      _moduleCount = _typeNumber * 4 + 17;
      _modules = function(moduleCount) {
        var modules = new Array(moduleCount);
        for (var row = 0; row < moduleCount; row += 1) {
          modules[row] = new Array(moduleCount);
          for (var col = 0; col < moduleCount; col += 1) {
            modules[row][col] = null;
          }
        }
        return modules;
      }(_moduleCount);

      setupPositionProbePattern(0, 0);
      setupPositionProbePattern(_moduleCount - 7, 0);
      setupPositionProbePattern(0, _moduleCount - 7);
      setupPositionAdjustPattern();
      setupTimingPattern();
      setupTypeInfo(test, maskPattern);

      if (_typeNumber >= 7) {
        setupTypeNumber(test);
      }

      if (_dataCache == null) {
        _dataCache = createData(_typeNumber, _errorCorrectionLevel, _dataList);
      }

      mapData(_dataCache, maskPattern);
    };

    var setupPositionProbePattern = function(row, col) {

      for (var r = -1; r <= 7; r += 1) {

        if (row + r <= -1 || _moduleCount <= row + r) continue;

        for (var c = -1; c <= 7; c += 1) {

          if (col + c <= -1 || _moduleCount <= col + c) continue;

          if ( (0 <= r && r <= 6 && (c == 0 || c == 6) )
              || (0 <= c && c <= 6 && (r == 0 || r == 6) )
              || (2 <= r && r <= 4 && 2 <= c && c <= 4) ) {
            _modules[row + r][col + c] = true;
          } else {
            _modules[row + r][col + c] = false;
          }
        }
      }
    };

    var getBestMaskPattern = function() {

      var minLostPoint = 0;
      var pattern = 0;

      for (var i = 0; i < 8; i += 1) {

        makeImpl(true, i);

        var lostPoint = QRUtil.getLostPoint(_this);

        if (i == 0 || minLostPoint > lostPoint) {
          minLostPoint = lostPoint;
          pattern = i;
        }
      }

      return pattern;
    };

    var setupTimingPattern = function() {

      for (var r = 8; r < _moduleCount - 8; r += 1) {
        if (_modules[r][6] != null) {
          continue;
        }
        _modules[r][6] = (r % 2 == 0);
      }

      for (var c = 8; c < _moduleCount - 8; c += 1) {
        if (_modules[6][c] != null) {
          continue;
        }
        _modules[6][c] = (c % 2 == 0);
      }
    };

    var setupPositionAdjustPattern = function() {

      var pos = QRUtil.getPatternPosition(_typeNumber);

      for (var i = 0; i < pos.length; i += 1) {

        for (var j = 0; j < pos.length; j += 1) {

          var row = pos[i];
          var col = pos[j];

          if (_modules[row][col] != null) {
            continue;
          }

          for (var r = -2; r <= 2; r += 1) {

            for (var c = -2; c <= 2; c += 1) {

              if (r == -2 || r == 2 || c == -2 || c == 2
                  || (r == 0 && c == 0) ) {
                _modules[row + r][col + c] = true;
              } else {
                _modules[row + r][col + c] = false;
              }
            }
          }
        }
      }
    };

    var setupTypeNumber = function(test) {

      var bits = QRUtil.getBCHTypeNumber(_typeNumber);

      for (var i = 0; i < 18; i += 1) {
        var mod = (!test && ( (bits >> i) & 1) == 1);
        _modules[Math.floor(i / 3)][i % 3 + _moduleCount - 8 - 3] = mod;
      }

      for (var i = 0; i < 18; i += 1) {
        var mod = (!test && ( (bits >> i) & 1) == 1);
        _modules[i % 3 + _moduleCount - 8 - 3][Math.floor(i / 3)] = mod;
      }
    };

    var setupTypeInfo = function(test, maskPattern) {

      var data = (_errorCorrectionLevel << 3) | maskPattern;
      var bits = QRUtil.getBCHTypeInfo(data);

      // vertical
      for (var i = 0; i < 15; i += 1) {

        var mod = (!test && ( (bits >> i) & 1) == 1);

        if (i < 6) {
          _modules[i][8] = mod;
        } else if (i < 8) {
          _modules[i + 1][8] = mod;
        } else {
          _modules[_moduleCount - 15 + i][8] = mod;
        }
      }

      // horizontal
      for (var i = 0; i < 15; i += 1) {

        var mod = (!test && ( (bits >> i) & 1) == 1);

        if (i < 8) {
          _modules[8][_moduleCount - i - 1] = mod;
        } else if (i < 9) {
          _modules[8][15 - i - 1 + 1] = mod;
        } else {
          _modules[8][15 - i - 1] = mod;
        }
      }

      // fixed module
      _modules[_moduleCount - 8][8] = (!test);
    };

    var mapData = function(data, maskPattern) {

      var inc = -1;
      var row = _moduleCount - 1;
      var bitIndex = 7;
      var byteIndex = 0;
      var maskFunc = QRUtil.getMaskFunction(maskPattern);

      for (var col = _moduleCount - 1; col > 0; col -= 2) {

        if (col == 6) col -= 1;

        while (true) {

          for (var c = 0; c < 2; c += 1) {

            if (_modules[row][col - c] == null) {

              var dark = false;

              if (byteIndex < data.length) {
                dark = ( ( (data[byteIndex] >>> bitIndex) & 1) == 1);
              }

              var mask = maskFunc(row, col - c);

              if (mask) {
                dark = !dark;
              }

              _modules[row][col - c] = dark;
              bitIndex -= 1;

              if (bitIndex == -1) {
                byteIndex += 1;
                bitIndex = 7;
              }
            }
          }

          row += inc;

          if (row < 0 || _moduleCount <= row) {
            row -= inc;
            inc = -inc;
            break;
          }
        }
      }
    };

    var createBytes = function(buffer, rsBlocks) {

      var offset = 0;

      var maxDcCount = 0;
      var maxEcCount = 0;

      var dcdata = new Array(rsBlocks.length);
      var ecdata = new Array(rsBlocks.length);

      for (var r = 0; r < rsBlocks.length; r += 1) {

        var dcCount = rsBlocks[r].dataCount;
        var ecCount = rsBlocks[r].totalCount - dcCount;

        maxDcCount = Math.max(maxDcCount, dcCount);
        maxEcCount = Math.max(maxEcCount, ecCount);

        dcdata[r] = new Array(dcCount);

        for (var i = 0; i < dcdata[r].length; i += 1) {
          dcdata[r][i] = 0xff & buffer.getBuffer()[i + offset];
        }
        offset += dcCount;

        var rsPoly = QRUtil.getErrorCorrectPolynomial(ecCount);
        var rawPoly = qrPolynomial(dcdata[r], rsPoly.getLength() - 1);

        var modPoly = rawPoly.mod(rsPoly);
        ecdata[r] = new Array(rsPoly.getLength() - 1);
        for (var i = 0; i < ecdata[r].length; i += 1) {
          var modIndex = i + modPoly.getLength() - ecdata[r].length;
          ecdata[r][i] = (modIndex >= 0)? modPoly.getAt(modIndex) : 0;
        }
      }

      var totalCodeCount = 0;
      for (var i = 0; i < rsBlocks.length; i += 1) {
        totalCodeCount += rsBlocks[i].totalCount;
      }

      var data = new Array(totalCodeCount);
      var index = 0;

      for (var i = 0; i < maxDcCount; i += 1) {
        for (var r = 0; r < rsBlocks.length; r += 1) {
          if (i < dcdata[r].length) {
            data[index] = dcdata[r][i];
            index += 1;
          }
        }
      }

      for (var i = 0; i < maxEcCount; i += 1) {
        for (var r = 0; r < rsBlocks.length; r += 1) {
          if (i < ecdata[r].length) {
            data[index] = ecdata[r][i];
            index += 1;
          }
        }
      }

      return data;
    };

    var createData = function(typeNumber, errorCorrectionLevel, dataList) {

      var rsBlocks = QRRSBlock.getRSBlocks(typeNumber, errorCorrectionLevel);

      var buffer = qrBitBuffer();

      for (var i = 0; i < dataList.length; i += 1) {
        var data = dataList[i];
        buffer.put(data.getMode(), 4);
        buffer.put(data.getLength(), QRUtil.getLengthInBits(data.getMode(), typeNumber) );
        data.write(buffer);
      }

      // calc num max data.
      var totalDataCount = 0;
      for (var i = 0; i < rsBlocks.length; i += 1) {
        totalDataCount += rsBlocks[i].dataCount;
      }

      if (buffer.getLengthInBits() > totalDataCount * 8) {
        throw 'code length overflow. ('
          + buffer.getLengthInBits()
          + '>'
          + totalDataCount * 8
          + ')';
      }

      // end code
      if (buffer.getLengthInBits() + 4 <= totalDataCount * 8) {
        buffer.put(0, 4);
      }

      // padding
      while (buffer.getLengthInBits() % 8 != 0) {
        buffer.putBit(false);
      }

      // padding
      while (true) {

        if (buffer.getLengthInBits() >= totalDataCount * 8) {
          break;
        }
        buffer.put(PAD0, 8);

        if (buffer.getLengthInBits() >= totalDataCount * 8) {
          break;
        }
        buffer.put(PAD1, 8);
      }

      return createBytes(buffer, rsBlocks);
    };

    _this.addData = function(data, mode) {

      mode = mode || 'Byte';

      var newData = null;

      switch(mode) {
      case 'Numeric' :
        newData = qrNumber(data);
        break;
      case 'Alphanumeric' :
        newData = qrAlphaNum(data);
        break;
      case 'Byte' :
        newData = qr8BitByte(data);
        break;
      case 'Kanji' :
        newData = qrKanji(data);
        break;
      default :
        throw 'mode:' + mode;
      }

      _dataList.push(newData);
      _dataCache = null;
    };

    _this.isDark = function(row, col) {
      if (row < 0 || _moduleCount <= row || col < 0 || _moduleCount <= col) {
        throw row + ',' + col;
      }
      return _modules[row][col];
    };

    _this.getModuleCount = function() {
      return _moduleCount;
    };

    _this.make = function() {
      if (_typeNumber < 1) {
        var typeNumber = 1;

        for (; typeNumber < 40; typeNumber++) {
          var rsBlocks = QRRSBlock.getRSBlocks(typeNumber, _errorCorrectionLevel);
          var buffer = qrBitBuffer();

          for (var i = 0; i < _dataList.length; i++) {
            var data = _dataList[i];
            buffer.put(data.getMode(), 4);
            buffer.put(data.getLength(), QRUtil.getLengthInBits(data.getMode(), typeNumber) );
            data.write(buffer);
          }

          var totalDataCount = 0;
          for (var i = 0; i < rsBlocks.length; i++) {
            totalDataCount += rsBlocks[i].dataCount;
          }

          if (buffer.getLengthInBits() <= totalDataCount * 8) {
            break;
          }
        }

        _typeNumber = typeNumber;
      }

      makeImpl(false, getBestMaskPattern() );
    };

    _this.createTableTag = function(cellSize, margin) {

      cellSize = cellSize || 2;
      margin = (typeof margin == 'undefined')? cellSize * 4 : margin;

      var qrHtml = '';

      qrHtml += '<table style="';
      qrHtml += ' border-width: 0px; border-style: none;';
      qrHtml += ' border-collapse: collapse;';
      qrHtml += ' padding: 0px; margin: ' + margin + 'px;';
      qrHtml += '">';
      qrHtml += '<tbody>';

      for (var r = 0; r < _this.getModuleCount(); r += 1) {

        qrHtml += '<tr>';

        for (var c = 0; c < _this.getModuleCount(); c += 1) {
          qrHtml += '<td style="';
          qrHtml += ' border-width: 0px; border-style: none;';
          qrHtml += ' border-collapse: collapse;';
          qrHtml += ' padding: 0px; margin: 0px;';
          qrHtml += ' width: ' + cellSize + 'px;';
          qrHtml += ' height: ' + cellSize + 'px;';
          qrHtml += ' background-color: ';
          qrHtml += _this.isDark(r, c)? '#000000' : '#ffffff';
          qrHtml += ';';
          qrHtml += '"/>';
        }

        qrHtml += '</tr>';
      }

      qrHtml += '</tbody>';
      qrHtml += '</table>';

      return qrHtml;
    };

    _this.createSvgTag = function(cellSize, margin, alt, title) {

      var opts = {};
      if (typeof arguments[0] == 'object') {
        // Called by options.
        opts = arguments[0];
        // overwrite cellSize and margin.
        cellSize = opts.cellSize;
        margin = opts.margin;
        alt = opts.alt;
        title = opts.title;
      }

      cellSize = cellSize || 2;
      margin = (typeof margin == 'undefined')? cellSize * 4 : margin;

      // Compose alt property surrogate
      alt = (typeof alt === 'string') ? {text: alt} : alt || {};
      alt.text = alt.text || null;
      alt.id = (alt.text) ? alt.id || 'qrcode-description' : null;

      // Compose title property surrogate
      title = (typeof title === 'string') ? {text: title} : title || {};
      title.text = title.text || null;
      title.id = (title.text) ? title.id || 'qrcode-title' : null;

      var size = _this.getModuleCount() * cellSize + margin * 2;
      var c, mc, r, mr, qrSvg='', rect;

      rect = 'l' + cellSize + ',0 0,' + cellSize +
        ' -' + cellSize + ',0 0,-' + cellSize + 'z ';

      qrSvg += '<svg version="1.1" xmlns="http://www.w3.org/2000/svg"';
      qrSvg += !opts.scalable ? ' width="' + size + 'px" height="' + size + 'px"' : '';
      qrSvg += ' viewBox="0 0 ' + size + ' ' + size + '" ';
      qrSvg += ' preserveAspectRatio="xMinYMin meet"';
      qrSvg += (title.text || alt.text) ? ' role="img" aria-labelledby="' +
          escapeXml([title.id, alt.id].join(' ').trim() ) + '"' : '';
      qrSvg += '>';
      qrSvg += (title.text) ? '<title id="' + escapeXml(title.id) + '">' +
          escapeXml(title.text) + '</title>' : '';
      qrSvg += (alt.text) ? '<description id="' + escapeXml(alt.id) + '">' +
          escapeXml(alt.text) + '</description>' : '';
      qrSvg += '<rect width="100%" height="100%" fill="white" cx="0" cy="0"/>';
      qrSvg += '<path d="';

      for (r = 0; r < _this.getModuleCount(); r += 1) {
        mr = r * cellSize + margin;
        for (c = 0; c < _this.getModuleCount(); c += 1) {
          if (_this.isDark(r, c) ) {
            mc = c*cellSize+margin;
            qrSvg += 'M' + mc + ',' + mr + rect;
          }
        }
      }

      qrSvg += '" stroke="transparent" fill="black"/>';
      qrSvg += '</svg>';

      return qrSvg;
    };

    _this.createDataURL = function(cellSize, margin) {

      cellSize = cellSize || 2;
      margin = (typeof margin == 'undefined')? cellSize * 4 : margin;

      var size = _this.getModuleCount() * cellSize + margin * 2;
      var min = margin;
      var max = size - margin;

      return createDataURL(size, size, function(x, y) {
        if (min <= x && x < max && min <= y && y < max) {
          var c = Math.floor( (x - min) / cellSize);
          var r = Math.floor( (y - min) / cellSize);
          return _this.isDark(r, c)? 0 : 1;
        } else {
          return 1;
        }
      } );
    };

    _this.createImgTag = function(cellSize, margin, alt) {

      cellSize = cellSize || 2;
      margin = (typeof margin == 'undefined')? cellSize * 4 : margin;

      var size = _this.getModuleCount() * cellSize + margin * 2;

      var img = '';
      img += '<img';
      img += '\u0020src="';
      img += _this.createDataURL(cellSize, margin);
      img += '"';
      img += '\u0020width="';
      img += size;
      img += '"';
      img += '\u0020height="';
      img += size;
      img += '"';
      if (alt) {
        img += '\u0020alt="';
        img += escapeXml(alt);
        img += '"';
      }
      img += '/>';

      return img;
    };

    var escapeXml = function(s) {
      var escaped = '';
      for (var i = 0; i < s.length; i += 1) {
        var c = s.charAt(i);
        switch(c) {
        case '<': escaped += '&lt;'; break;
        case '>': escaped += '&gt;'; break;
        case '&': escaped += '&amp;'; break;
        case '"': escaped += '&quot;'; break;
        default : escaped += c; break;
        }
      }
      return escaped;
    };

    var _createHalfASCII = function(margin) {
      var cellSize = 1;
      margin = (typeof margin == 'undefined')? cellSize * 2 : margin;

      var size = _this.getModuleCount() * cellSize + margin * 2;
      var min = margin;
      var max = size - margin;

      var y, x, r1, r2, p;

      var blocks = {
        '██': '█',
        '█ ': '▀',
        ' █': '▄',
        '  ': ' '
      };

      var blocksLastLineNoMargin = {
        '██': '▀',
        '█ ': '▀',
        ' █': ' ',
        '  ': ' '
      };

      var ascii = '';
      for (y = 0; y < size; y += 2) {
        r1 = Math.floor((y - min) / cellSize);
        r2 = Math.floor((y + 1 - min) / cellSize);
        for (x = 0; x < size; x += 1) {
          p = '█';

          if (min <= x && x < max && min <= y && y < max && _this.isDark(r1, Math.floor((x - min) / cellSize))) {
            p = ' ';
          }

          if (min <= x && x < max && min <= y+1 && y+1 < max && _this.isDark(r2, Math.floor((x - min) / cellSize))) {
            p += ' ';
          }
          else {
            p += '█';
          }

          // Output 2 characters per pixel, to create full square. 1 character per pixels gives only half width of square.
          ascii += (margin < 1 && y+1 >= max) ? blocksLastLineNoMargin[p] : blocks[p];
        }

        ascii += '\n';
      }

      if (size % 2 && margin > 0) {
        return ascii.substring(0, ascii.length - size - 1) + Array(size+1).join('▀');
      }

      return ascii.substring(0, ascii.length-1);
    };

    _this.createASCII = function(cellSize, margin) {
      cellSize = cellSize || 1;

      if (cellSize < 2) {
        return _createHalfASCII(margin);
      }

      cellSize -= 1;
      margin = (typeof margin == 'undefined')? cellSize * 2 : margin;

      var size = _this.getModuleCount() * cellSize + margin * 2;
      var min = margin;
      var max = size - margin;

      var y, x, r, p;

      var white = Array(cellSize+1).join('██');
      var black = Array(cellSize+1).join('  ');

      var ascii = '';
      var line = '';
      for (y = 0; y < size; y += 1) {
        r = Math.floor( (y - min) / cellSize);
        line = '';
        for (x = 0; x < size; x += 1) {
          p = 1;

          if (min <= x && x < max && min <= y && y < max && _this.isDark(r, Math.floor((x - min) / cellSize))) {
            p = 0;
          }

          // Output 2 characters per pixel, to create full square. 1 character per pixels gives only half width of square.
          line += p ? white : black;
        }

        for (r = 0; r < cellSize; r += 1) {
          ascii += line + '\n';
        }
      }

      return ascii.substring(0, ascii.length-1);
    };

    _this.renderTo2dContext = function(context, cellSize) {
      cellSize = cellSize || 2;
      var length = _this.getModuleCount();
      for (var row = 0; row < length; row++) {
        for (var col = 0; col < length; col++) {
          context.fillStyle = _this.isDark(row, col) ? 'black' : 'white';
          context.fillRect(row * cellSize, col * cellSize, cellSize, cellSize);
        }
      }
    }

    return _this;
  };

  //---------------------------------------------------------------------
  // qrcode.stringToBytes
  //---------------------------------------------------------------------

  qrcode.stringToBytesFuncs = {
    'default' : function(s) {
      var bytes = [];
      for (var i = 0; i < s.length; i += 1) {
        var c = s.charCodeAt(i);
        bytes.push(c & 0xff);
      }
      return bytes;
    }
  };

  qrcode.stringToBytes = qrcode.stringToBytesFuncs['default'];

  //---------------------------------------------------------------------
  // qrcode.createStringToBytes
  //---------------------------------------------------------------------

  /**
   * @param unicodeData base64 string of byte array.
   * [16bit Unicode],[16bit Bytes], ...
   * @param numChars
   */
  qrcode.createStringToBytes = function(unicodeData, numChars) {

    // create conversion map.

    var unicodeMap = function() {

      var bin = base64DecodeInputStream(unicodeData);
      var read = function() {
        var b = bin.read();
        if (b == -1) throw 'eof';
        return b;
      };

      var count = 0;
      var unicodeMap = {};
      while (true) {
        var b0 = bin.read();
        if (b0 == -1) break;
        var b1 = read();
        var b2 = read();
        var b3 = read();
        var k = String.fromCharCode( (b0 << 8) | b1);
        var v = (b2 << 8) | b3;
        unicodeMap[k] = v;
        count += 1;
      }
      if (count != numChars) {
        throw count + ' != ' + numChars;
      }

      return unicodeMap;
    }();

    var unknownChar = '?'.charCodeAt(0);

    return function(s) {
      var bytes = [];
      for (var i = 0; i < s.length; i += 1) {
        var c = s.charCodeAt(i);
        if (c < 128) {
          bytes.push(c);
        } else {
          var b = unicodeMap[s.charAt(i)];
          if (typeof b == 'number') {
            if ( (b & 0xff) == b) {
              // 1byte
              bytes.push(b);
            } else {
              // 2bytes
              bytes.push(b >>> 8);
              bytes.push(b & 0xff);
            }
          } else {
            bytes.push(unknownChar);
          }
        }
      }
      return bytes;
    };
  };

  //---------------------------------------------------------------------
  // QRMode
  //---------------------------------------------------------------------

  var QRMode = {
    MODE_NUMBER :    1 << 0,
    MODE_ALPHA_NUM : 1 << 1,
    MODE_8BIT_BYTE : 1 << 2,
    MODE_KANJI :     1 << 3
  };

  //---------------------------------------------------------------------
  // QRErrorCorrectionLevel
  //---------------------------------------------------------------------

  var QRErrorCorrectionLevel = {
    L : 1,
    M : 0,
    Q : 3,
    H : 2
  };

  //---------------------------------------------------------------------
  // QRMaskPattern
  //---------------------------------------------------------------------

  var QRMaskPattern = {
    PATTERN000 : 0,
    PATTERN001 : 1,
    PATTERN010 : 2,
    PATTERN011 : 3,
    PATTERN100 : 4,
    PATTERN101 : 5,
    PATTERN110 : 6,
    PATTERN111 : 7
  };

  //---------------------------------------------------------------------
  // QRUtil
  //---------------------------------------------------------------------

  var QRUtil = function() {

    var PATTERN_POSITION_TABLE = [
      [],
      [6, 18],
      [6, 22],
      [6, 26],
      [6, 30],
      [6, 34],
      [6, 22, 38],
      [6, 24, 42],
      [6, 26, 46],
      [6, 28, 50],
      [6, 30, 54],
      [6, 32, 58],
      [6, 34, 62],
      [6, 26, 46, 66],
      [6, 26, 48, 70],
      [6, 26, 50, 74],
      [6, 30, 54, 78],
      [6, 30, 56, 82],
      [6, 30, 58, 86],
      [6, 34, 62, 90],
      [6, 28, 50, 72, 94],
      [6, 26, 50, 74, 98],
      [6, 30, 54, 78, 102],
      [6, 28, 54, 80, 106],
      [6, 32, 58, 84, 110],
      [6, 30, 58, 86, 114],
      [6, 34, 62, 90, 118],
      [6, 26, 50, 74, 98, 122],
      [6, 30, 54, 78, 102, 126],
      [6, 26, 52, 78, 104, 130],
      [6, 30, 56, 82, 108, 134],
      [6, 34, 60, 86, 112, 138],
      [6, 30, 58, 86, 114, 142],
      [6, 34, 62, 90, 118, 146],
      [6, 30, 54, 78, 102, 126, 150],
      [6, 24, 50, 76, 102, 128, 154],
      [6, 28, 54, 80, 106, 132, 158],
      [6, 32, 58, 84, 110, 136, 162],
      [6, 26, 54, 82, 110, 138, 166],
      [6, 30, 58, 86, 114, 142, 170]
    ];
    var G15 = (1 << 10) | (1 << 8) | (1 << 5) | (1 << 4) | (1 << 2) | (1 << 1) | (1 << 0);
    var G18 = (1 << 12) | (1 << 11) | (1 << 10) | (1 << 9) | (1 << 8) | (1 << 5) | (1 << 2) | (1 << 0);
    var G15_MASK = (1 << 14) | (1 << 12) | (1 << 10) | (1 << 4) | (1 << 1);

    var _this = {};

    var getBCHDigit = function(data) {
      var digit = 0;
      while (data != 0) {
        digit += 1;
        data >>>= 1;
      }
      return digit;
    };

    _this.getBCHTypeInfo = function(data) {
      var d = data << 10;
      while (getBCHDigit(d) - getBCHDigit(G15) >= 0) {
        d ^= (G15 << (getBCHDigit(d) - getBCHDigit(G15) ) );
      }
      return ( (data << 10) | d) ^ G15_MASK;
    };

    _this.getBCHTypeNumber = function(data) {
      var d = data << 12;
      while (getBCHDigit(d) - getBCHDigit(G18) >= 0) {
        d ^= (G18 << (getBCHDigit(d) - getBCHDigit(G18) ) );
      }
      return (data << 12) | d;
    };

    _this.getPatternPosition = function(typeNumber) {
      return PATTERN_POSITION_TABLE[typeNumber - 1];
    };

    _this.getMaskFunction = function(maskPattern) {

      switch (maskPattern) {

      case QRMaskPattern.PATTERN000 :
        return function(i, j) { return (i + j) % 2 == 0; };
      case QRMaskPattern.PATTERN001 :
        return function(i, j) { return i % 2 == 0; };
      case QRMaskPattern.PATTERN010 :
        return function(i, j) { return j % 3 == 0; };
      case QRMaskPattern.PATTERN011 :
        return function(i, j) { return (i + j) % 3 == 0; };
      case QRMaskPattern.PATTERN100 :
        return function(i, j) { return (Math.floor(i / 2) + Math.floor(j / 3) ) % 2 == 0; };
      case QRMaskPattern.PATTERN101 :
        return function(i, j) { return (i * j) % 2 + (i * j) % 3 == 0; };
      case QRMaskPattern.PATTERN110 :
        return function(i, j) { return ( (i * j) % 2 + (i * j) % 3) % 2 == 0; };
      case QRMaskPattern.PATTERN111 :
        return function(i, j) { return ( (i * j) % 3 + (i + j) % 2) % 2 == 0; };

      default :
        throw 'bad maskPattern:' + maskPattern;
      }
    };

    _this.getErrorCorrectPolynomial = function(errorCorrectLength) {
      var a = qrPolynomial([1], 0);
      for (var i = 0; i < errorCorrectLength; i += 1) {
        a = a.multiply(qrPolynomial([1, QRMath.gexp(i)], 0) );
      }
      return a;
    };

    _this.getLengthInBits = function(mode, type) {

      if (1 <= type && type < 10) {

        // 1 - 9

        switch(mode) {
        case QRMode.MODE_NUMBER    : return 10;
        case QRMode.MODE_ALPHA_NUM : return 9;
        case QRMode.MODE_8BIT_BYTE : return 8;
        case QRMode.MODE_KANJI     : return 8;
        default :
          throw 'mode:' + mode;
        }

      } else if (type < 27) {

        // 10 - 26

        switch(mode) {
        case QRMode.MODE_NUMBER    : return 12;
        case QRMode.MODE_ALPHA_NUM : return 11;
        case QRMode.MODE_8BIT_BYTE : return 16;
        case QRMode.MODE_KANJI     : return 10;
        default :
          throw 'mode:' + mode;
        }

      } else if (type < 41) {

        // 27 - 40

        switch(mode) {
        case QRMode.MODE_NUMBER    : return 14;
        case QRMode.MODE_ALPHA_NUM : return 13;
        case QRMode.MODE_8BIT_BYTE : return 16;
        case QRMode.MODE_KANJI     : return 12;
        default :
          throw 'mode:' + mode;
        }

      } else {
        throw 'type:' + type;
      }
    };

    _this.getLostPoint = function(qrcode) {

      var moduleCount = qrcode.getModuleCount();

      var lostPoint = 0;

      // LEVEL1

      for (var row = 0; row < moduleCount; row += 1) {
        for (var col = 0; col < moduleCount; col += 1) {

          var sameCount = 0;
          var dark = qrcode.isDark(row, col);

          for (var r = -1; r <= 1; r += 1) {

            if (row + r < 0 || moduleCount <= row + r) {
              continue;
            }

            for (var c = -1; c <= 1; c += 1) {

              if (col + c < 0 || moduleCount <= col + c) {
                continue;
              }

              if (r == 0 && c == 0) {
                continue;
              }

              if (dark == qrcode.isDark(row + r, col + c) ) {
                sameCount += 1;
              }
            }
          }

          if (sameCount > 5) {
            lostPoint += (3 + sameCount - 5);
          }
        }
      };

      // LEVEL2

      for (var row = 0; row < moduleCount - 1; row += 1) {
        for (var col = 0; col < moduleCount - 1; col += 1) {
          var count = 0;
          if (qrcode.isDark(row, col) ) count += 1;
          if (qrcode.isDark(row + 1, col) ) count += 1;
          if (qrcode.isDark(row, col + 1) ) count += 1;
          if (qrcode.isDark(row + 1, col + 1) ) count += 1;
          if (count == 0 || count == 4) {
            lostPoint += 3;
          }
        }
      }

      // LEVEL3

      for (var row = 0; row < moduleCount; row += 1) {
        for (var col = 0; col < moduleCount - 6; col += 1) {
          if (qrcode.isDark(row, col)
              && !qrcode.isDark(row, col + 1)
              &&  qrcode.isDark(row, col + 2)
              &&  qrcode.isDark(row, col + 3)
              &&  qrcode.isDark(row, col + 4)
              && !qrcode.isDark(row, col + 5)
              &&  qrcode.isDark(row, col + 6) ) {
            lostPoint += 40;
          }
        }
      }

      for (var col = 0; col < moduleCount; col += 1) {
        for (var row = 0; row < moduleCount - 6; row += 1) {
          if (qrcode.isDark(row, col)
              && !qrcode.isDark(row + 1, col)
              &&  qrcode.isDark(row + 2, col)
              &&  qrcode.isDark(row + 3, col)
              &&  qrcode.isDark(row + 4, col)
              && !qrcode.isDark(row + 5, col)
              &&  qrcode.isDark(row + 6, col) ) {
            lostPoint += 40;
          }
        }
      }

      // LEVEL4

      var darkCount = 0;

      for (var col = 0; col < moduleCount; col += 1) {
        for (var row = 0; row < moduleCount; row += 1) {
          if (qrcode.isDark(row, col) ) {
            darkCount += 1;
          }
        }
      }

      var ratio = Math.abs(100 * darkCount / moduleCount / moduleCount - 50) / 5;
      lostPoint += ratio * 10;

      return lostPoint;
    };

    return _this;
  }();

  //---------------------------------------------------------------------
  // QRMath
  //---------------------------------------------------------------------

  var QRMath = function() {

    var EXP_TABLE = new Array(256);
    var LOG_TABLE = new Array(256);

    // initialize tables
    for (var i = 0; i < 8; i += 1) {
      EXP_TABLE[i] = 1 << i;
    }
    for (var i = 8; i < 256; i += 1) {
      EXP_TABLE[i] = EXP_TABLE[i - 4]
        ^ EXP_TABLE[i - 5]
        ^ EXP_TABLE[i - 6]
        ^ EXP_TABLE[i - 8];
    }
    for (var i = 0; i < 255; i += 1) {
      LOG_TABLE[EXP_TABLE[i] ] = i;
    }

    var _this = {};

    _this.glog = function(n) {

      if (n < 1) {
        throw 'glog(' + n + ')';
      }

      return LOG_TABLE[n];
    };

    _this.gexp = function(n) {

      while (n < 0) {
        n += 255;
      }

      while (n >= 256) {
        n -= 255;
      }

      return EXP_TABLE[n];
    };

    return _this;
  }();

  //---------------------------------------------------------------------
  // qrPolynomial
  //---------------------------------------------------------------------

  function qrPolynomial(num, shift) {

    if (typeof num.length == 'undefined') {
      throw num.length + '/' + shift;
    }

    var _num = function() {
      var offset = 0;
      while (offset < num.length && num[offset] == 0) {
        offset += 1;
      }
      var _num = new Array(num.length - offset + shift);
      for (var i = 0; i < num.length - offset; i += 1) {
        _num[i] = num[i + offset];
      }
      return _num;
    }();

    var _this = {};

    _this.getAt = function(index) {
      return _num[index];
    };

    _this.getLength = function() {
      return _num.length;
    };

    _this.multiply = function(e) {

      var num = new Array(_this.getLength() + e.getLength() - 1);

      for (var i = 0; i < _this.getLength(); i += 1) {
        for (var j = 0; j < e.getLength(); j += 1) {
          num[i + j] ^= QRMath.gexp(QRMath.glog(_this.getAt(i) ) + QRMath.glog(e.getAt(j) ) );
        }
      }

      return qrPolynomial(num, 0);
    };

    _this.mod = function(e) {

      if (_this.getLength() - e.getLength() < 0) {
        return _this;
      }

      var ratio = QRMath.glog(_this.getAt(0) ) - QRMath.glog(e.getAt(0) );

      var num = new Array(_this.getLength() );
      for (var i = 0; i < _this.getLength(); i += 1) {
        num[i] = _this.getAt(i);
      }

      for (var i = 0; i < e.getLength(); i += 1) {
        num[i] ^= QRMath.gexp(QRMath.glog(e.getAt(i) ) + ratio);
      }

      // recursive call
      return qrPolynomial(num, 0).mod(e);
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // QRRSBlock
  //---------------------------------------------------------------------

  var QRRSBlock = function() {

    var RS_BLOCK_TABLE = [

      // L
      // M
      // Q
      // H

      // 1
      [1, 26, 19],
      [1, 26, 16],
      [1, 26, 13],
      [1, 26, 9],

      // 2
      [1, 44, 34],
      [1, 44, 28],
      [1, 44, 22],
      [1, 44, 16],

      // 3
      [1, 70, 55],
      [1, 70, 44],
      [2, 35, 17],
      [2, 35, 13],

      // 4
      [1, 100, 80],
      [2, 50, 32],
      [2, 50, 24],
      [4, 25, 9],

      // 5
      [1, 134, 108],
      [2, 67, 43],
      [2, 33, 15, 2, 34, 16],
      [2, 33, 11, 2, 34, 12],

      // 6
      [2, 86, 68],
      [4, 43, 27],
      [4, 43, 19],
      [4, 43, 15],

      // 7
      [2, 98, 78],
      [4, 49, 31],
      [2, 32, 14, 4, 33, 15],
      [4, 39, 13, 1, 40, 14],

      // 8
      [2, 121, 97],
      [2, 60, 38, 2, 61, 39],
      [4, 40, 18, 2, 41, 19],
      [4, 40, 14, 2, 41, 15],

      // 9
      [2, 146, 116],
      [3, 58, 36, 2, 59, 37],
      [4, 36, 16, 4, 37, 17],
      [4, 36, 12, 4, 37, 13],

      // 10
      [2, 86, 68, 2, 87, 69],
      [4, 69, 43, 1, 70, 44],
      [6, 43, 19, 2, 44, 20],
      [6, 43, 15, 2, 44, 16],

      // 11
      [4, 101, 81],
      [1, 80, 50, 4, 81, 51],
      [4, 50, 22, 4, 51, 23],
      [3, 36, 12, 8, 37, 13],

      // 12
      [2, 116, 92, 2, 117, 93],
      [6, 58, 36, 2, 59, 37],
      [4, 46, 20, 6, 47, 21],
      [7, 42, 14, 4, 43, 15],

      // 13
      [4, 133, 107],
      [8, 59, 37, 1, 60, 38],
      [8, 44, 20, 4, 45, 21],
      [12, 33, 11, 4, 34, 12],

      // 14
      [3, 145, 115, 1, 146, 116],
      [4, 64, 40, 5, 65, 41],
      [11, 36, 16, 5, 37, 17],
      [11, 36, 12, 5, 37, 13],

      // 15
      [5, 109, 87, 1, 110, 88],
      [5, 65, 41, 5, 66, 42],
      [5, 54, 24, 7, 55, 25],
      [11, 36, 12, 7, 37, 13],

      // 16
      [5, 122, 98, 1, 123, 99],
      [7, 73, 45, 3, 74, 46],
      [15, 43, 19, 2, 44, 20],
      [3, 45, 15, 13, 46, 16],

      // 17
      [1, 135, 107, 5, 136, 108],
      [10, 74, 46, 1, 75, 47],
      [1, 50, 22, 15, 51, 23],
      [2, 42, 14, 17, 43, 15],

      // 18
      [5, 150, 120, 1, 151, 121],
      [9, 69, 43, 4, 70, 44],
      [17, 50, 22, 1, 51, 23],
      [2, 42, 14, 19, 43, 15],

      // 19
      [3, 141, 113, 4, 142, 114],
      [3, 70, 44, 11, 71, 45],
      [17, 47, 21, 4, 48, 22],
      [9, 39, 13, 16, 40, 14],

      // 20
      [3, 135, 107, 5, 136, 108],
      [3, 67, 41, 13, 68, 42],
      [15, 54, 24, 5, 55, 25],
      [15, 43, 15, 10, 44, 16],

      // 21
      [4, 144, 116, 4, 145, 117],
      [17, 68, 42],
      [17, 50, 22, 6, 51, 23],
      [19, 46, 16, 6, 47, 17],

      // 22
      [2, 139, 111, 7, 140, 112],
      [17, 74, 46],
      [7, 54, 24, 16, 55, 25],
      [34, 37, 13],

      // 23
      [4, 151, 121, 5, 152, 122],
      [4, 75, 47, 14, 76, 48],
      [11, 54, 24, 14, 55, 25],
      [16, 45, 15, 14, 46, 16],

      // 24
      [6, 147, 117, 4, 148, 118],
      [6, 73, 45, 14, 74, 46],
      [11, 54, 24, 16, 55, 25],
      [30, 46, 16, 2, 47, 17],

      // 25
      [8, 132, 106, 4, 133, 107],
      [8, 75, 47, 13, 76, 48],
      [7, 54, 24, 22, 55, 25],
      [22, 45, 15, 13, 46, 16],

      // 26
      [10, 142, 114, 2, 143, 115],
      [19, 74, 46, 4, 75, 47],
      [28, 50, 22, 6, 51, 23],
      [33, 46, 16, 4, 47, 17],

      // 27
      [8, 152, 122, 4, 153, 123],
      [22, 73, 45, 3, 74, 46],
      [8, 53, 23, 26, 54, 24],
      [12, 45, 15, 28, 46, 16],

      // 28
      [3, 147, 117, 10, 148, 118],
      [3, 73, 45, 23, 74, 46],
      [4, 54, 24, 31, 55, 25],
      [11, 45, 15, 31, 46, 16],

      // 29
      [7, 146, 116, 7, 147, 117],
      [21, 73, 45, 7, 74, 46],
      [1, 53, 23, 37, 54, 24],
      [19, 45, 15, 26, 46, 16],

      // 30
      [5, 145, 115, 10, 146, 116],
      [19, 75, 47, 10, 76, 48],
      [15, 54, 24, 25, 55, 25],
      [23, 45, 15, 25, 46, 16],

      // 31
      [13, 145, 115, 3, 146, 116],
      [2, 74, 46, 29, 75, 47],
      [42, 54, 24, 1, 55, 25],
      [23, 45, 15, 28, 46, 16],

      // 32
      [17, 145, 115],
      [10, 74, 46, 23, 75, 47],
      [10, 54, 24, 35, 55, 25],
      [19, 45, 15, 35, 46, 16],

      // 33
      [17, 145, 115, 1, 146, 116],
      [14, 74, 46, 21, 75, 47],
      [29, 54, 24, 19, 55, 25],
      [11, 45, 15, 46, 46, 16],

      // 34
      [13, 145, 115, 6, 146, 116],
      [14, 74, 46, 23, 75, 47],
      [44, 54, 24, 7, 55, 25],
      [59, 46, 16, 1, 47, 17],

      // 35
      [12, 151, 121, 7, 152, 122],
      [12, 75, 47, 26, 76, 48],
      [39, 54, 24, 14, 55, 25],
      [22, 45, 15, 41, 46, 16],

      // 36
      [6, 151, 121, 14, 152, 122],
      [6, 75, 47, 34, 76, 48],
      [46, 54, 24, 10, 55, 25],
      [2, 45, 15, 64, 46, 16],

      // 37
      [17, 152, 122, 4, 153, 123],
      [29, 74, 46, 14, 75, 47],
      [49, 54, 24, 10, 55, 25],
      [24, 45, 15, 46, 46, 16],

      // 38
      [4, 152, 122, 18, 153, 123],
      [13, 74, 46, 32, 75, 47],
      [48, 54, 24, 14, 55, 25],
      [42, 45, 15, 32, 46, 16],

      // 39
      [20, 147, 117, 4, 148, 118],
      [40, 75, 47, 7, 76, 48],
      [43, 54, 24, 22, 55, 25],
      [10, 45, 15, 67, 46, 16],

      // 40
      [19, 148, 118, 6, 149, 119],
      [18, 75, 47, 31, 76, 48],
      [34, 54, 24, 34, 55, 25],
      [20, 45, 15, 61, 46, 16]
    ];

    var qrRSBlock = function(totalCount, dataCount) {
      var _this = {};
      _this.totalCount = totalCount;
      _this.dataCount = dataCount;
      return _this;
    };

    var _this = {};

    var getRsBlockTable = function(typeNumber, errorCorrectionLevel) {

      switch(errorCorrectionLevel) {
      case QRErrorCorrectionLevel.L :
        return RS_BLOCK_TABLE[(typeNumber - 1) * 4 + 0];
      case QRErrorCorrectionLevel.M :
        return RS_BLOCK_TABLE[(typeNumber - 1) * 4 + 1];
      case QRErrorCorrectionLevel.Q :
        return RS_BLOCK_TABLE[(typeNumber - 1) * 4 + 2];
      case QRErrorCorrectionLevel.H :
        return RS_BLOCK_TABLE[(typeNumber - 1) * 4 + 3];
      default :
        return undefined;
      }
    };

    _this.getRSBlocks = function(typeNumber, errorCorrectionLevel) {

      var rsBlock = getRsBlockTable(typeNumber, errorCorrectionLevel);

      if (typeof rsBlock == 'undefined') {
        throw 'bad rs block @ typeNumber:' + typeNumber +
            '/errorCorrectionLevel:' + errorCorrectionLevel;
      }

      var length = rsBlock.length / 3;

      var list = [];

      for (var i = 0; i < length; i += 1) {

        var count = rsBlock[i * 3 + 0];
        var totalCount = rsBlock[i * 3 + 1];
        var dataCount = rsBlock[i * 3 + 2];

        for (var j = 0; j < count; j += 1) {
          list.push(qrRSBlock(totalCount, dataCount) );
        }
      }

      return list;
    };

    return _this;
  }();

  //---------------------------------------------------------------------
  // qrBitBuffer
  //---------------------------------------------------------------------

  var qrBitBuffer = function() {

    var _buffer = [];
    var _length = 0;

    var _this = {};

    _this.getBuffer = function() {
      return _buffer;
    };

    _this.getAt = function(index) {
      var bufIndex = Math.floor(index / 8);
      return ( (_buffer[bufIndex] >>> (7 - index % 8) ) & 1) == 1;
    };

    _this.put = function(num, length) {
      for (var i = 0; i < length; i += 1) {
        _this.putBit( ( (num >>> (length - i - 1) ) & 1) == 1);
      }
    };

    _this.getLengthInBits = function() {
      return _length;
    };

    _this.putBit = function(bit) {

      var bufIndex = Math.floor(_length / 8);
      if (_buffer.length <= bufIndex) {
        _buffer.push(0);
      }

      if (bit) {
        _buffer[bufIndex] |= (0x80 >>> (_length % 8) );
      }

      _length += 1;
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // qrNumber
  //---------------------------------------------------------------------

  var qrNumber = function(data) {

    var _mode = QRMode.MODE_NUMBER;
    var _data = data;

    var _this = {};

    _this.getMode = function() {
      return _mode;
    };

    _this.getLength = function(buffer) {
      return _data.length;
    };

    _this.write = function(buffer) {

      var data = _data;

      var i = 0;

      while (i + 2 < data.length) {
        buffer.put(strToNum(data.substring(i, i + 3) ), 10);
        i += 3;
      }

      if (i < data.length) {
        if (data.length - i == 1) {
          buffer.put(strToNum(data.substring(i, i + 1) ), 4);
        } else if (data.length - i == 2) {
          buffer.put(strToNum(data.substring(i, i + 2) ), 7);
        }
      }
    };

    var strToNum = function(s) {
      var num = 0;
      for (var i = 0; i < s.length; i += 1) {
        num = num * 10 + chatToNum(s.charAt(i) );
      }
      return num;
    };

    var chatToNum = function(c) {
      if ('0' <= c && c <= '9') {
        return c.charCodeAt(0) - '0'.charCodeAt(0);
      }
      throw 'illegal char :' + c;
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // qrAlphaNum
  //---------------------------------------------------------------------

  var qrAlphaNum = function(data) {

    var _mode = QRMode.MODE_ALPHA_NUM;
    var _data = data;

    var _this = {};

    _this.getMode = function() {
      return _mode;
    };

    _this.getLength = function(buffer) {
      return _data.length;
    };

    _this.write = function(buffer) {

      var s = _data;

      var i = 0;

      while (i + 1 < s.length) {
        buffer.put(
          getCode(s.charAt(i) ) * 45 +
          getCode(s.charAt(i + 1) ), 11);
        i += 2;
      }

      if (i < s.length) {
        buffer.put(getCode(s.charAt(i) ), 6);
      }
    };

    var getCode = function(c) {

      if ('0' <= c && c <= '9') {
        return c.charCodeAt(0) - '0'.charCodeAt(0);
      } else if ('A' <= c && c <= 'Z') {
        return c.charCodeAt(0) - 'A'.charCodeAt(0) + 10;
      } else {
        switch (c) {
        case ' ' : return 36;
        case '$' : return 37;
        case '%' : return 38;
        case '*' : return 39;
        case '+' : return 40;
        case '-' : return 41;
        case '.' : return 42;
        case '/' : return 43;
        case ':' : return 44;
        default :
          throw 'illegal char :' + c;
        }
      }
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // qr8BitByte
  //---------------------------------------------------------------------

  var qr8BitByte = function(data) {

    var _mode = QRMode.MODE_8BIT_BYTE;
    var _data = data;
    var _bytes = qrcode.stringToBytes(data);

    var _this = {};

    _this.getMode = function() {
      return _mode;
    };

    _this.getLength = function(buffer) {
      return _bytes.length;
    };

    _this.write = function(buffer) {
      for (var i = 0; i < _bytes.length; i += 1) {
        buffer.put(_bytes[i], 8);
      }
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // qrKanji
  //---------------------------------------------------------------------

  var qrKanji = function(data) {

    var _mode = QRMode.MODE_KANJI;
    var _data = data;

    var stringToBytes = qrcode.stringToBytesFuncs['SJIS'];
    if (!stringToBytes) {
      throw 'sjis not supported.';
    }
    !function(c, code) {
      // self test for sjis support.
      var test = stringToBytes(c);
      if (test.length != 2 || ( (test[0] << 8) | test[1]) != code) {
        throw 'sjis not supported.';
      }
    }('\u53cb', 0x9746);

    var _bytes = stringToBytes(data);

    var _this = {};

    _this.getMode = function() {
      return _mode;
    };

    _this.getLength = function(buffer) {
      return ~~(_bytes.length / 2);
    };

    _this.write = function(buffer) {

      var data = _bytes;

      var i = 0;

      while (i + 1 < data.length) {

        var c = ( (0xff & data[i]) << 8) | (0xff & data[i + 1]);

        if (0x8140 <= c && c <= 0x9FFC) {
          c -= 0x8140;
        } else if (0xE040 <= c && c <= 0xEBBF) {
          c -= 0xC140;
        } else {
          throw 'illegal char at ' + (i + 1) + '/' + c;
        }

        c = ( (c >>> 8) & 0xff) * 0xC0 + (c & 0xff);

        buffer.put(c, 13);

        i += 2;
      }

      if (i < data.length) {
        throw 'illegal char at ' + (i + 1);
      }
    };

    return _this;
  };

  //=====================================================================
  // GIF Support etc.
  //

  //---------------------------------------------------------------------
  // byteArrayOutputStream
  //---------------------------------------------------------------------

  var byteArrayOutputStream = function() {

    var _bytes = [];

    var _this = {};

    _this.writeByte = function(b) {
      _bytes.push(b & 0xff);
    };

    _this.writeShort = function(i) {
      _this.writeByte(i);
      _this.writeByte(i >>> 8);
    };

    _this.writeBytes = function(b, off, len) {
      off = off || 0;
      len = len || b.length;
      for (var i = 0; i < len; i += 1) {
        _this.writeByte(b[i + off]);
      }
    };

    _this.writeString = function(s) {
      for (var i = 0; i < s.length; i += 1) {
        _this.writeByte(s.charCodeAt(i) );
      }
    };

    _this.toByteArray = function() {
      return _bytes;
    };

    _this.toString = function() {
      var s = '';
      s += '[';
      for (var i = 0; i < _bytes.length; i += 1) {
        if (i > 0) {
          s += ',';
        }
        s += _bytes[i];
      }
      s += ']';
      return s;
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // base64EncodeOutputStream
  //---------------------------------------------------------------------

  var base64EncodeOutputStream = function() {

    var _buffer = 0;
    var _buflen = 0;
    var _length = 0;
    var _base64 = '';

    var _this = {};

    var writeEncoded = function(b) {
      _base64 += String.fromCharCode(encode(b & 0x3f) );
    };

    var encode = function(n) {
      if (n < 0) {
        // error.
      } else if (n < 26) {
        return 0x41 + n;
      } else if (n < 52) {
        return 0x61 + (n - 26);
      } else if (n < 62) {
        return 0x30 + (n - 52);
      } else if (n == 62) {
        return 0x2b;
      } else if (n == 63) {
        return 0x2f;
      }
      throw 'n:' + n;
    };

    _this.writeByte = function(n) {

      _buffer = (_buffer << 8) | (n & 0xff);
      _buflen += 8;
      _length += 1;

      while (_buflen >= 6) {
        writeEncoded(_buffer >>> (_buflen - 6) );
        _buflen -= 6;
      }
    };

    _this.flush = function() {

      if (_buflen > 0) {
        writeEncoded(_buffer << (6 - _buflen) );
        _buffer = 0;
        _buflen = 0;
      }

      if (_length % 3 != 0) {
        // padding
        var padlen = 3 - _length % 3;
        for (var i = 0; i < padlen; i += 1) {
          _base64 += '=';
        }
      }
    };

    _this.toString = function() {
      return _base64;
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // base64DecodeInputStream
  //---------------------------------------------------------------------

  var base64DecodeInputStream = function(str) {

    var _str = str;
    var _pos = 0;
    var _buffer = 0;
    var _buflen = 0;

    var _this = {};

    _this.read = function() {

      while (_buflen < 8) {

        if (_pos >= _str.length) {
          if (_buflen == 0) {
            return -1;
          }
          throw 'unexpected end of file./' + _buflen;
        }

        var c = _str.charAt(_pos);
        _pos += 1;

        if (c == '=') {
          _buflen = 0;
          return -1;
        } else if (c.match(/^\s$/) ) {
          // ignore if whitespace.
          continue;
        }

        _buffer = (_buffer << 6) | decode(c.charCodeAt(0) );
        _buflen += 6;
      }

      var n = (_buffer >>> (_buflen - 8) ) & 0xff;
      _buflen -= 8;
      return n;
    };

    var decode = function(c) {
      if (0x41 <= c && c <= 0x5a) {
        return c - 0x41;
      } else if (0x61 <= c && c <= 0x7a) {
        return c - 0x61 + 26;
      } else if (0x30 <= c && c <= 0x39) {
        return c - 0x30 + 52;
      } else if (c == 0x2b) {
        return 62;
      } else if (c == 0x2f) {
        return 63;
      } else {
        throw 'c:' + c;
      }
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // gifImage (B/W)
  //---------------------------------------------------------------------

  var gifImage = function(width, height) {

    var _width = width;
    var _height = height;
    var _data = new Array(width * height);

    var _this = {};

    _this.setPixel = function(x, y, pixel) {
      _data[y * _width + x] = pixel;
    };

    _this.write = function(out) {

      //---------------------------------
      // GIF Signature

      out.writeString('GIF87a');

      //---------------------------------
      // Screen Descriptor

      out.writeShort(_width);
      out.writeShort(_height);

      out.writeByte(0x80); // 2bit
      out.writeByte(0);
      out.writeByte(0);

      //---------------------------------
      // Global Color Map

      // black
      out.writeByte(0x00);
      out.writeByte(0x00);
      out.writeByte(0x00);

      // white
      out.writeByte(0xff);
      out.writeByte(0xff);
      out.writeByte(0xff);

      //---------------------------------
      // Image Descriptor

      out.writeString(',');
      out.writeShort(0);
      out.writeShort(0);
      out.writeShort(_width);
      out.writeShort(_height);
      out.writeByte(0);

      //---------------------------------
      // Local Color Map

      //---------------------------------
      // Raster Data

      var lzwMinCodeSize = 2;
      var raster = getLZWRaster(lzwMinCodeSize);

      out.writeByte(lzwMinCodeSize);

      var offset = 0;

      while (raster.length - offset > 255) {
        out.writeByte(255);
        out.writeBytes(raster, offset, 255);
        offset += 255;
      }

      out.writeByte(raster.length - offset);
      out.writeBytes(raster, offset, raster.length - offset);
      out.writeByte(0x00);

      //---------------------------------
      // GIF Terminator
      out.writeString(';');
    };

    var bitOutputStream = function(out) {

      var _out = out;
      var _bitLength = 0;
      var _bitBuffer = 0;

      var _this = {};

      _this.write = function(data, length) {

        if ( (data >>> length) != 0) {
          throw 'length over';
        }

        while (_bitLength + length >= 8) {
          _out.writeByte(0xff & ( (data << _bitLength) | _bitBuffer) );
          length -= (8 - _bitLength);
          data >>>= (8 - _bitLength);
          _bitBuffer = 0;
          _bitLength = 0;
        }

        _bitBuffer = (data << _bitLength) | _bitBuffer;
        _bitLength = _bitLength + length;
      };

      _this.flush = function() {
        if (_bitLength > 0) {
          _out.writeByte(_bitBuffer);
        }
      };

      return _this;
    };

    var getLZWRaster = function(lzwMinCodeSize) {

      var clearCode = 1 << lzwMinCodeSize;
      var endCode = (1 << lzwMinCodeSize) + 1;
      var bitLength = lzwMinCodeSize + 1;

      // Setup LZWTable
      var table = lzwTable();

      for (var i = 0; i < clearCode; i += 1) {
        table.add(String.fromCharCode(i) );
      }
      table.add(String.fromCharCode(clearCode) );
      table.add(String.fromCharCode(endCode) );

      var byteOut = byteArrayOutputStream();
      var bitOut = bitOutputStream(byteOut);

      // clear code
      bitOut.write(clearCode, bitLength);

      var dataIndex = 0;

      var s = String.fromCharCode(_data[dataIndex]);
      dataIndex += 1;

      while (dataIndex < _data.length) {

        var c = String.fromCharCode(_data[dataIndex]);
        dataIndex += 1;

        if (table.contains(s + c) ) {

          s = s + c;

        } else {

          bitOut.write(table.indexOf(s), bitLength);

          if (table.size() < 0xfff) {

            if (table.size() == (1 << bitLength) ) {
              bitLength += 1;
            }

            table.add(s + c);
          }

          s = c;
        }
      }

      bitOut.write(table.indexOf(s), bitLength);

      // end code
      bitOut.write(endCode, bitLength);

      bitOut.flush();

      return byteOut.toByteArray();
    };

    var lzwTable = function() {

      var _map = {};
      var _size = 0;

      var _this = {};

      _this.add = function(key) {
        if (_this.contains(key) ) {
          throw 'dup key:' + key;
        }
        _map[key] = _size;
        _size += 1;
      };

      _this.size = function() {
        return _size;
      };

      _this.indexOf = function(key) {
        return _map[key];
      };

      _this.contains = function(key) {
        return typeof _map[key] != 'undefined';
      };

      return _this;
    };

    return _this;
  };

  var createDataURL = function(width, height, getPixel) {
    var gif = gifImage(width, height);
    for (var y = 0; y < height; y += 1) {
      for (var x = 0; x < width; x += 1) {
        gif.setPixel(x, y, getPixel(x, y) );
      }
    }

    var b = byteArrayOutputStream();
    gif.write(b);

    var base64 = base64EncodeOutputStream();
    var bytes = b.toByteArray();
    for (var i = 0; i < bytes.length; i += 1) {
      base64.writeByte(bytes[i]);
    }
    base64.flush();

    return 'data:image/gif;base64,' + base64;
  };

  //---------------------------------------------------------------------
  // returns qrcode function.

  return qrcode;
}();

// multibyte support
!function() {

  qrcode.stringToBytesFuncs['UTF-8'] = function(s) {
    // http://stackoverflow.com/questions/18729405/how-to-convert-utf8-string-to-byte-array
    function toUTF8Array(str) {
      var utf8 = [];
      for (var i=0; i < str.length; i++) {
        var charcode = str.charCodeAt(i);
        if (charcode < 0x80) utf8.push(charcode);
        else if (charcode < 0x800) {
          utf8.push(0xc0 | (charcode >> 6),
              0x80 | (charcode & 0x3f));
        }
        else if (charcode < 0xd800 || charcode >= 0xe000) {
          utf8.push(0xe0 | (charcode >> 12),
              0x80 | ((charcode>>6) & 0x3f),
              0x80 | (charcode & 0x3f));
        }
        // surrogate pair
        else {
          i++;
          // UTF-16 encodes 0x10000-0x10FFFF by
          // subtracting 0x10000 and splitting the
          // 20 bits of 0x0-0xFFFFF into two halves
          charcode = 0x10000 + (((charcode & 0x3ff)<<10)
            | (str.charCodeAt(i) & 0x3ff));
          utf8.push(0xf0 | (charcode >>18),
              0x80 | ((charcode>>12) & 0x3f),
              0x80 | ((charcode>>6) & 0x3f),
              0x80 | (charcode & 0x3f));
        }
      }
      return utf8;
    }
    return toUTF8Array(s);
  };

}();

(function (factory) {
  if (typeof define === 'function' && define.amd) {
      define([], factory);
  } else if (typeof exports === 'object') {
      module.exports = factory();
  }
}(function () {
    return qrcode;
}));

  return qrcode;
  })();

  // ------------------------------------------------------------------ helpers
  const $ = (s, r = document) => r.querySelector(s);
  const esc = (s) => String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  const enc = encodeURIComponent;
  const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
  const isIOS = /iPad|iPhone|iPod/.test(navigator.userAgent) || (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);
  // Lien web uniquement : l'adresse affichée reste celle du site (pas de #/title/… visible ni modifiable à la main).
  // La page en cours est gardée en mémoire et dans l'historique du navigateur (retour arrière intact). Applis : inchangé.
  const MASK_URL = !(window.Capacitor && Capacitor.getPlatform && Capacitor.getPlatform() !== "web");
  let VHASH = (MASK_URL && history.state && history.state.tvoH) || "";
  const curHash = () => (MASK_URL ? VHASH : location.hash);
  /** Change de page (même chose que location.hash = …, mais la page est connue tout de suite sur le lien web). */
  const setHash = (h) => { if (MASK_URL) VHASH = h; location.hash = h; };
  /** Prend la page demandée dans l'adresse, puis efface l'adresse (même entrée d'historique). */
  function maskUrl() {
    if (!MASK_URL) return;
    const h = location.hash;
    if (h && h.startsWith("#/")) VHASH = h;
    else if (h) return; // autre chose qu'une page TVO : on n'y touche pas
    try { history.replaceState({ ...(history.state || {}), tvoH: VHASH }, "", location.pathname + location.search); } catch { /* */ }
  }
  const isNative = !!(window.Capacitor && window.Capacitor.isNativePlatform && window.Capacitor.isNativePlatform());
  const VERSION = window.TVO_VERSION || { code: 0, name: "dev", repo: "mansstyle59/VOoTV" };
  // Vrai site web dans Safari (ni appli installée, ni écran d'accueil) : la barre d'adresse occupe déjà le bas
  if (!(window.Capacitor && Capacitor.isNativePlatform && Capacitor.isNativePlatform()) && !navigator.standalone && !matchMedia("(display-mode: standalone)").matches) document.documentElement.classList.add("is-web");
  // Version de l'appli réellement installée (la mise à jour à l'ouverture ne change que le code, pas les icônes)
  const SHELL = VERSION.shell != null ? VERSION.shell : VERSION.code;
  const ICONS_SINCE = 252; // première appli iPhone avec les nouvelles icônes
  const CAM_SINCE = 298; // première appli installée qui a le droit d'utiliser l'appareil photo (scanner le QR code famille)

  const ICON = {
    sun: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.900 4.900l1.400 1.400M17.700 17.700l1.400 1.400M2 12h2M20 12h2M4.900 19.100l1.400-1.400M17.700 6.300l1.400-1.400"/></svg>',
    moon: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12.800A9 9 0 1 1 11.200 3a7 7 0 0 0 9.800 9.800z"/></svg>',
    sun2: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M12 3a9 9 0 0 0 0 18z" fill="currentColor"/></svg>',
    star: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="m12 2 3 6.5 7 .8-5.2 4.8 1.4 7L12 17.600 5.800 21.100l1.400-7L2 9.300l7-.8z"/></svg>',
    gift: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="8" width="18" height="4" rx="1"/><path d="M5 12v8h14v-8M12 8v12M12 8c-2.500 0-4-1-4-2.500S9.500 3 12 8zm0 0c2.500 0 4-1 4-2.500S14.500 3 12 8z"/></svg>',
    layers: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="m12 3 9 5-9 5-9-5z"/><path d="m3 13 9 5 9-5"/></svg>',
    trophy: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M8 4h8v6a4 4 0 0 1-8 0zM8 6H4v1a4 4 0 0 0 4 4M16 6h4v1a4 4 0 0 1-4 4M12 14v4M8 21h8"/></svg>',
    home: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 3 2 11h3v9h6v-6h2v6h6v-9h3z"/></svg>',
    movie: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zm6 4v8l6-4z"/></svg>',
    series: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M3 6h18v12H3zm2 2v8h14V8zM8 2l4 3 4-3 1 1-3 3h-4L7 3z"/></svg>',
    search: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>',
    list: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 21s-7.5-4.6-9.5-9.2C1 8.3 3.2 5 6.6 5c2 0 3.4 1.1 4.4 2.4C12 6.1 13.4 5 15.4 5 18.8 5 21 8.3 19.5 11.8 17.5 16.4 12 21 12 21z"/></svg>',
    settings: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M19.4 13a7.7 7.7 0 0 0 0-2l2-1.6-2-3.4-2.4 1a7.6 7.6 0 0 0-1.7-1L15 3.5h-4L10.7 6a7.6 7.6 0 0 0-1.7 1l-2.4-1-2 3.4L4.6 11a7.7 7.7 0 0 0 0 2l-2 1.6 2 3.4 2.4-1a7.6 7.6 0 0 0 1.7 1l.3 2.5h4l.3-2.5a7.6 7.6 0 0 0 1.7-1l2.4 1 2-3.4zM12 15.5A3.5 3.5 0 1 1 12 8.5a3.5 3.5 0 0 1 0 7z"/></svg>',
    play: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M7 4v16l13-8z"/></svg>',
    plus: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><path d="M12 5v14M5 12h14"/></svg>',
    check: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"><path d="m5 12 5 5 9-10"/></svg>',
    back: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="m15 5-7 7 7 7"/></svg>',
    close: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><path d="M6 6l12 12M18 6 6 18"/></svg>',
    edit: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M3 17.2V21h3.8l11-11-3.8-3.8zM20.7 7a1 1 0 0 0 0-1.4l-2.3-2.3a1 1 0 0 0-1.4 0l-1.8 1.8 3.8 3.8z"/></svg>',
    up: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="m6 15 6-6 6 6"/></svg>',
    live: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="12" r="2.2" fill="currentColor"/><path d="M8.2 8.2a5.4 5.4 0 0 0 0 7.6M15.8 8.2a5.4 5.4 0 0 1 0 7.6M5.2 5.2a9.6 9.6 0 0 0 0 13.6M18.8 5.2a9.6 9.6 0 0 1 0 13.6"/></svg>',
    trend: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="m3 17 6-6 4 4 8-8"/><path d="M15 7h6v6"/></svg>',
    grid: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><rect x="3.5" y="3.5" width="7" height="7" rx="2"/><rect x="13.5" y="3.5" width="7" height="7" rx="2"/><rect x="3.5" y="13.5" width="7" height="7" rx="2"/><rect x="13.5" y="13.5" width="7" height="7" rx="2"/></svg>',
    clap: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linejoin="round"><rect x="3" y="9" width="18" height="12" rx="2"/><path d="m3 9 2.5-5 15 2.5-1 2.5"/></svg>',
    bolt: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M13 2 4 14h7l-1 8 9-12h-7z"/></svg>',
    mask: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M4 4h16v6a8 8 0 0 1-16 0zm4 5.5a1.5 1.5 0 1 0 0 .01M16 9.5a1.5 1.5 0 1 0 0 .01M8 13c1 2 7 2 8 0"/></svg>',
    ufo: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><ellipse cx="12" cy="13" rx="9" ry="3.5"/><path d="M7 11a5 5 0 0 1 10 0M8 18l-1 3M16 18l1 3M12 17v4"/></svg>',
    ghost: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 2a8 8 0 0 0-8 8v12l3-2 2.5 2 2.5-2 2.5 2 2.5-2 3 2V10a8 8 0 0 0-8-8zm-3 7.5a1.5 1.5 0 1 1 0 3 1.5 1.5 0 0 1 0-3zm6 0a1.5 1.5 0 1 1 0 3 1.5 1.5 0 0 1 0-3z"/></svg>',
    knife: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"><path d="M20 3 6 17l-2 4 4-2L22 5z"/><path d="m12 11 2 2"/></svg>',
    heart: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M12 20s-7-4.4-8.8-8.8C2 7.9 4 5 7.2 5c1.9 0 3.2 1 4.8 2.6C13.6 6 14.9 5 16.8 5 20 5 22 7.9 20.8 11.2 19 15.6 12 20 12 20z"/></svg>',
    smile: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><circle cx="12" cy="12" r="9"/><path d="M8 14s1.5 2.5 4 2.5 4-2.5 4-2.5M9 9.5h.01M15 9.5h.01"/></svg>',
    doc: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><circle cx="12" cy="12" r="9"/><path d="m10 8 6 4-6 4z" fill="currentColor"/></svg>',
    more: '<svg viewBox="0 0 24 24" fill="currentColor"><circle cx="6" cy="9" r="1.8"/><circle cx="12" cy="9" r="1.8"/><circle cx="18" cy="9" r="1.8"/><circle cx="6" cy="15" r="1.8"/><circle cx="12" cy="15" r="1.8"/><circle cx="18" cy="15" r="1.8"/></svg>',
    trash: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M9 3h6l1 2h4v2H4V5h4zm-3 6h12l-1 12H7z"/></svg>',
  };
  // Logo vectoriel dans le code : toujours net, et mis à jour avec l'appli (sans réinstaller)
  // Images de marque relues en ligne à chaque ouverture (la mise à jour automatique ne contient que le code) ; secours : fichier intégré
  // Titres dont la langue d'origine est le français : leur VO est le français (les sources sans langue indiquée comptent comme VF).
  const FR_ORIG = new Set();
  const BRAND = "https://raw.githubusercontent.com/mansstyle59/VOoTV/main/mobile/www/";
  const BIMG = (f, cls = "", alt = "") => `<img class="${cls}" src="${BRAND}${f}" data-local="${f}" onerror="if(this.dataset.local){this.src=this.dataset.local;this.dataset.local=''}" alt="${alt}">`;
  // Logo TVO (fond transparent) ; lettres foncées en thème clair
  const LOGO_SVG = `<span class="tvo-logo" role="img" aria-label="TVO">${BIMG("logo-tvo.png", "tl-w", "TVO")}${BIMG("logo-tvo-sombre.png", "tl-d")}</span>`;
  const LOGO = `<span class="logo">${LOGO_SVG}</span>`;
  // ---------- Son d'ouverture (fabriqué en direct, aucun fichier) : souffle puis « boum » + accord lumineux quand l'accueil apparaît.
  // Désactivable dans Réglages › Apparence. Respecte le bouton silencieux de l'iPhone.
  let IA = null;
  const introOn = () => { try { return JSON.parse(localStorage.getItem("tvo.intro_sound") || "true") !== false; } catch { return true; } };
  function introCtx() { if (!introOn()) return null; try { IA = IA || new (window.AudioContext || window.webkitAudioContext)(); if (IA.state === "suspended") IA.resume(); return IA.state === "running" || IA.state === "suspended" ? IA : null; } catch { return null; } }
  function introWhoosh() {
    const c = introCtx(); if (!c) return;
    try {
      const len = c.sampleRate * 1.2, b = c.createBuffer(1, len, c.sampleRate), d = b.getChannelData(0);
      for (let i = 0; i < len; i++) d[i] = Math.random() * 2 - 1;
      const src = c.createBufferSource(); src.buffer = b;
      const f = c.createBiquadFilter(); f.type = "bandpass"; f.Q.value = 0.8; f.frequency.setValueAtTime(300, c.currentTime); f.frequency.exponentialRampToValueAtTime(2600, c.currentTime + 1.1);
      const g = c.createGain(); g.gain.setValueAtTime(0.0001, c.currentTime); g.gain.exponentialRampToValueAtTime(0.09, c.currentTime + 0.9); g.gain.exponentialRampToValueAtTime(0.0001, c.currentTime + 1.2);
      src.connect(f).connect(g).connect(c.destination); src.start();
    } catch { /* */ }
  }
  function introBoom() {
    const c = introCtx(); if (!c) return;
    try {
      const t = c.currentTime + 0.05, out = c.createGain(); out.gain.value = 0.5; out.connect(c.destination);
      // Boum grave qui descend
      const o = c.createOscillator(), g = c.createGain(); o.type = "sine"; o.frequency.setValueAtTime(75, t); o.frequency.exponentialRampToValueAtTime(38, t + 0.9);
      g.gain.setValueAtTime(0.0001, t); g.gain.exponentialRampToValueAtTime(0.9, t + 0.015); g.gain.exponentialRampToValueAtTime(0.0001, t + 1.4);
      o.connect(g).connect(out); o.start(t); o.stop(t + 1.5);
      // Accord lumineux (mi majeur)
      [164.81, 246.94, 329.63, 415.3, 493.88].forEach((fq, k) => {
        const n = c.createOscillator(), ng = c.createGain(); n.type = k < 2 ? "triangle" : "sine"; n.frequency.value = fq;
        ng.gain.setValueAtTime(0.0001, t); ng.gain.exponentialRampToValueAtTime(0.11, t + 0.05); ng.gain.exponentialRampToValueAtTime(0.0001, t + 1.6 + k * 0.1);
        n.connect(ng).connect(out); n.start(t); n.stop(t + 1.9);
      });
    } catch { /* */ }
  }
  // Affiches gardées pour l'ouverture, la connexion et « Qui regarde ? » (liste à part pour les profils enfants)
  const wallKey = (kids) => (kids ? "tvo.authwall_kids" : "tvo.authwall");
  const wallHTML = (posters, rows, per) => {
    const mix = posters.slice().sort(() => Math.random() - .5);
    return Array.from({ length: rows }, (_, r) => `<div>${Array.from({ length: per }, (_, i) => `<img src="https://image.tmdb.org/t/p/w185${mix[(r * per + i) % mix.length]}" alt="" decoding="async" onload="this.className='on'">`).join("")}</div>`).join("");
  };
  /**
   * Écran d'ouverture : le logo se pose sur le mur d'affiches, puis tout s'efface en fondu sur l'accueil.
   * Créé ici (l'ancienne page d'origine peut ne pas l'avoir). Tout vient du téléphone : rien n'attend Internet.
   */
  const SP_HOLD = 1300, SP_T0 = performance.now();
  (() => {
    let sp = document.getElementById("splash");
    if (!sp) { sp = document.createElement("div"); sp.id = "splash"; document.body.prepend(sp); }
    const rd = (k) => { try { return JSON.parse(localStorage.getItem(k)); } catch { return null; } };
    const ps = rd("tvo.profiles"), cur = rd("tvo.current"), p = Array.isArray(ps) ? ps.find((x) => x && x.id === cur) : null;
    const wall = ((rd(wallKey(p && p.kids)) || {}).p) || [];
    const h = new Date().getHours(), hello = (h >= 18 || h < 6 ? "Bonsoir" : "Bonjour") + (p && p.name ? " " + p.name : "");
    // iPhone : l'image de lancement montre déjà le logo à cette place, il ne doit pas repartir de zéro
    const still = !!(window.Capacitor && window.Capacitor.getPlatform && window.Capacitor.getPlatform() === "ios");
    sp.className = "splash" + (still ? " still" : "");
    if (p && typeof p.color === "number") sp.style.setProperty("--sp-c", "#" + (p.color & 0xffffff).toString(16).padStart(6, "0"));
    else if (p && /^#[0-9a-f]{6}$/i.test(p.color || "")) sp.style.setProperty("--sp-c", p.color);
    // Logo déjà affiché par la page : on ne le recrée pas, son entrée continue sans à-coup
    if (!sp.querySelector(".sp-o")) sp.innerHTML = '<span class="sp-logo" role="img" aria-label="TVO"><img class="sp-tv" src="logo-tvo.png" alt=""><img class="sp-o" src="logo-tvo.png" alt=""></span>';
    sp.insertAdjacentHTML("beforeend", `<div class="sp-wall" aria-hidden="true">${wall.length > 8 ? wallHTML(wall, 5, 7) : ""}</div><div class="sp-shade" aria-hidden="true"></div>
      <div class="sp-txt"><b id="spHello"></b><span>Films et séries</span></div>
      <div class="sp-foot"><span class="sp-bar"><i></i></span><small id="splashMsg"></small></div>`);
    sp.querySelector("#spHello").textContent = hello;
    introWhoosh();
  })();
  const MARK = BIMG("logo-mark.png", "mark", "TVO");

  // ------------------------------------------------------------------ storage
  const LS = {
    get(k, d) { try { const v = localStorage.getItem("tvo." + k); return v ? JSON.parse(v) : d; } catch { return d; } },
    set(k, v) { try { localStorage.setItem("tvo." + k, JSON.stringify(v)); } catch { /* quota */ } },
    del(k) { localStorage.removeItem("tvo." + k); },
  };
  /** Thème : « glass » (Liquid Glass, par défaut) ou « classic ». */
  const theme = () => (LS.get("theme", "glass") === "classic" ? "classic" : "glass");
  function setTheme(t) { LS.set("theme", t); document.documentElement.classList.toggle("glass", t === "glass"); }
  setTheme(theme());
  // Ambiance du mode sombre : fond noir OLED (pas de gris), halos discrets à la couleur du profil et logo en filigrane
  const AMBS = [["oled", "Noir OLED", "Noir profond, halo léger"], ["nuit", "Bleu nuit", "Bleu très sombre"], ["aurore", "Aurore", "Halos colorés qui bougent doucement"], ["profil", "Couleur du profil", "Le fond prend la teinte du profil"]];
  // Mêmes ambiances en thème clair, avec leur version claire
  const AMBS_LIGHT = { oled: ["Blanc pur", "Blanc lumineux, halo léger"], nuit: ["Bleu ciel", "Bleu très doux"], aurore: ["Aurore pastel", "Halos pastel qui bougent doucement"], profil: ["Couleur du profil", "Le fond prend une touche de la couleur du profil"] };
  const amb = () => { const a = LS.get("amb", "profil"); return AMBS.some((x) => x[0] === a) ? a : "profil"; };
  // Icône de l'appli choisie (iPhone) : l'accueil prend sa couleur (ex. rouge pour Noël, or pour Or)
  const ICON_TINT = { IconTurquoise: "#14b8c4", IconNoel: "#d0102b", IconOr: "#d4a13a" };
  const iconTint = () => ICON_TINT[LS.get("icon_theme", "")] || null;
  const accentFor = (p) => iconTint() || (p && p.color);
  function setAmb(a) {
    LS.set("amb", a); document.documentElement.dataset.amb = iconTint() ? "profil" : a;
    document.documentElement.dataset.ic = LS.get("icon_theme", "") || "";
    if (!document.getElementById("amb")) { const d = document.createElement("div"); d.id = "amb"; d.setAttribute("aria-hidden", "true");
      d.innerHTML = '<i class="g1"></i><i class="g2"></i><i class="g3"></i>' + BIMG("logo-mark.png", "wm") + ''; document.body.prepend(d); }
  }
  setAmb(amb());

  // Couleur d'accent = couleur du profil actif (boutons, onglet actif, liens, barres…). Les variantes sont calculées pour rester lisibles.
  function applyAccent(hex) {
    let st = document.getElementById("accentStyle");
    const m = /^#([0-9a-f]{6})$/i.exec(hex || "");
    if (!m) { if (st) st.textContent = ""; return; }
    const n = parseInt(m[1], 16), rgb = [(n >> 16) & 255, (n >> 8) & 255, n & 255];
    const lin = (v) => { v /= 255; return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); };
    const lum = (c) => 0.2126 * lin(c[0]) + 0.7152 * lin(c[1]) + 0.0722 * lin(c[2]);
    const ratio = (a, b) => { const x = lum(a), y = lum(b); return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05); };
    const mix = (c, t, k) => c.map((v, i) => Math.round(v + (t[i] - v) * k));
    const hexOf = (c) => "#" + c.map((v) => v.toString(16).padStart(2, "0")).join("");
    const W = [255, 255, 255], K = [0, 0, 0];
    // Fond de bouton : assez foncé pour un texte blanc lisible
    let acc = rgb.slice(); for (let i = 0; i < 20 && ratio(acc, W) < 3.4; i++) acc = mix(acc, K, 0.08);
    // Version claire pour textes/icônes sur fond sombre
    let hi = rgb.slice(); for (let i = 0; i < 20 && ratio(hi, [20, 20, 20]) < 6; i++) hi = mix(hi, W, 0.1);
    // Version foncée pour textes sur fond clair
    let lo = rgb.slice(); for (let i = 0; i < 20 && ratio(lo, W) < 5.5; i++) lo = mix(lo, K, 0.08);
    const dk = mix(acc, K, 0.25);
    if (!st) { st = document.createElement("style"); st.id = "accentStyle"; document.head.appendChild(st); }
    st.textContent = `:root{--acc:${hexOf(acc)};--acc-hi:${hexOf(hi)};--acc-lo:${hexOf(lo)};--acc-dk:${hexOf(dk)};--acc-rgb:${acc.join(",")}}`;
    const tc = document.querySelector('meta[name="theme-color"]'); if (tc && document.documentElement.getAttribute("data-mode") !== "light") tc.setAttribute("content", "#000000");
  }
  /** Mode d'affichage : « auto » (suit l'iPhone / l'ordinateur), « dark » (sombre) ou « light » (clair). */
  const MODES = ["auto", "dark", "light"];
  // Thème clair supprimé : TVO est toujours en sombre
  const viewMode = () => "dark";
  const mq = window.matchMedia ? window.matchMedia("(prefers-color-scheme: light)") : null;
  function applyMode() {
    const light = false;
    const root = document.documentElement;
    root.dataset.mode = light ? "light" : "dark";
    const tc = document.querySelector('meta[name="theme-color"]');
    if (tc) tc.setAttribute("content", light ? "#f2f3f6" : "#000000");
    const sb = document.querySelector('meta[name="apple-mobile-web-app-status-bar-style"]');
    if (sb) sb.setAttribute("content", light ? "default" : "black");
    // L'heure et la batterie de l'iPhone suivent le réglage du téléphone (clair/sombre). Si le mode choisi dans TVO est
    // l'inverse, on teinte la bande du haut dans la couleur attendue par l'heure pour qu'elle reste lisible.
    const sysLight = !!(mq && mq.matches);
    // Appli installée récente : TVO choisit la couleur de l'heure et de la batterie, la bande du haut suit le thème
    const SBP = window.Capacitor && Capacitor.Plugins && Capacitor.Plugins.StatusBar;
    if (SBP && SBP.setStyle) { SBP.setStyle({ style: light ? "LIGHT" : "DARK" }).catch(() => {}); delete root.dataset.sb; }
    else if (light !== sysLight) root.dataset.sb = sysLight ? "light" : "dark"; else delete root.dataset.sb;
  }
  function setMode(m) { LS.set("mode", MODES.includes(m) ? m : "auto"); applyMode(); }
  if (mq) (mq.addEventListener ? mq.addEventListener("change", applyMode) : mq.addListener && mq.addListener(applyMode));
  applyMode();


  const GENRES = ["Action", "Adventure", "Animation", "Comedy", "Crime", "Documentary", "Drama", "Family", "Fantasy",
    "History", "Horror", "Mystery", "Romance", "Sci-Fi", "Thriller", "War", "Western"];
  const HOME_GENRES = ["Action", "Comedy", "Animation", "Sci-Fi", "Horror", "Thriller", "Drama", "Documentary"];
  const GENRE_FR = { Action: "Action", Adventure: "Aventure", Animation: "Animation", Biography: "Biographie", Comedy: "Comédie",
    Crime: "Policier", Documentary: "Documentaire", Drama: "Drame", Family: "Famille", Fantasy: "Fantastique", History: "Histoire",
    Horror: "Horreur", Music: "Musique", Mystery: "Mystère", Romance: "Romance", "Sci-Fi": "Science-fiction", Sport: "Sport",
    Thriller: "Thriller", War: "Guerre", Western: "Western", "Reality-TV": "Téléréalité", News: "Actualités" };
  const genreLabel = (g) => GENRE_FR[g] || g;
  const typeLabel = (t, plural = true) => ({ movie: plural ? "Films" : "Film", series: plural ? "Séries" : "Série", anime: "Anime", tv: "TV", channel: "Chaînes" }[t] || t);
  const catalogTitle = (type, name) => {
    const t = typeLabel(type);
    switch ((name || "").toLowerCase()) {
      case "popular": case "top": return `${t} populaires`;
      case "featured": return `${t} les mieux notés`;
      case "new": return `Nouveautés · ${t}`;
      default: return `${name} · ${t}`;
    }
  };
  const COLORS = ["#8B5CF6", "#22D3EE", "#F97316", "#10B981", "#EC4899", "#EAB308", "#3B82F6", "#EF4444"];

  const CINEMETA = {
    url: "https://v3-cinemeta.strem.io",
    manifest: {
      id: "com.linvo.cinemeta", name: "Cinemeta", version: "3.0", description: "Catalogues et fiches des films et séries",
      types: ["movie", "series"], resources: [{ name: "catalog" }, { name: "meta" }], idPrefixes: ["tt"],
      catalogs: [
        { type: "movie", id: "top", name: "Popular", extra: [{ name: "genre", options: GENRES }, { name: "search" }, { name: "skip" }] },
        { type: "series", id: "top", name: "Popular", extra: [{ name: "genre", options: GENRES }, { name: "search" }, { name: "skip" }] },
        { type: "movie", id: "imdbRating", name: "Featured", extra: [{ name: "genre", options: GENRES }, { name: "skip" }] },
        { type: "series", id: "imdbRating", name: "Featured", extra: [{ name: "genre", options: GENRES }, { name: "skip" }] },
      ],
    },
  };
  const SUGGESTED = [["https://opensubtitles-v3.strem.io/manifest.json", "Sous-titres OpenSubtitles (gratuit)"]];

  const S = {
    profiles: LS.get("profiles", []),
    addons: LS.get("addons", [CINEMETA]),
    profile: null,
    lib: [],
    prog: [],
    player: (LS.get("player_reset1", false) ? LS.get("player", "tvo") : (LS.set("player_reset1", true), LS.set("player", "tvo"), "tvo")), // tvo | vlc | infuse (lecteur TVO par défaut)
  };

  // ------------------------------------------------------------------ accès des profils (géré par l'administrateur)
  const today = () => new Date().toISOString().slice(0, 10);
  const usedToday = (pid) => ((LS.get("usage", {})[pid] || {})[today()] || 0);
  function addUsage(pid, min) { const u = LS.get("usage", {}); const d = (u[pid] = u[pid] || {}); d[today()] = (d[today()] || 0) + min;
    Object.keys(d).forEach((k) => { if (k < today().slice(0, 8)) delete d[k]; }); LS.set("usage", u); }
  /** Raison pour laquelle un profil ne peut pas regarder maintenant (ou null). L'administrateur n'est jamais bloqué. */
  function profileBlock(p) {
    if (!p || isAdmin(p)) return null;
    if (p.disabled) return "Ce profil est désactivé par le profil principal.";
    return null;
  }
  const fmtClock = (t) => { t = Math.max(0, Math.floor(t || 0)); const h = Math.floor(t / 3600), mm = Math.floor((t % 3600) / 60), ss = t % 60; return (h ? h + ":" + String(mm).padStart(2, "0") : mm) + ":" + String(ss).padStart(2, "0"); };
  const fmtMin = (m) => (m >= 60 ? `${Math.floor(m / 60)} h${m % 60 ? " " + String(Math.round(m % 60)).padStart(2, "0") : ""}` : `${Math.round(m)} min`);
  function profileStatus(p) {
    if (isAdmin(p)) return [isAccountAdmin() ? "Profil administrateur" : "Profil principal", "admin"];
    if (p.disabled) return ["Désactivé", "off"];
    if (p.kids) return ["Enfant", "kid"];
    return ["Standard", "std"];
  }
  // Compte le temps de visionnage du profil en cours (vidéo en lecture uniquement)
  setInterval(() => {
    const v = document.querySelector("#player video"); if (!S.profile || !v || v.paused || $("#player").hidden) return;
    addUsage(S.profile.id, 0.5);
    const b = profileBlock(S.profile); if (b) { try { closePlayer(); } catch {} toast(b, 5000); go("#/profiles"); }
  }, 30000);

  function selectProfile(p) {
    S.profile = p; LS.set("current", p.id); applyAccent(accentFor(p));
    S.lib = LS.get("lib." + p.id, []);
    S.prog = LS.get("prog." + p.id, []);
    noteNext(1500);
  }
  // Profils : enregistrés tout de suite sur le téléphone, puis envoyés aux autres appareils sans attendre
  const saveProfiles = () => { LS.set("profiles", S.profiles); clearTimeout(syncTimer); setTimeout(() => syncNow(), 300); };
  const saveAddons = (user = true) => { LS.set("addons", S.addons); if (user) { LS.set("addons_t", Date.now()); changed(); publishShared(); } };
  // ---------- Add-ons partagés par l'administrateur (Denis) avec les comptes de la famille qu'il autorise
  let SHARED = LS.get("shared_addons", { addons: [], tmdbKey: null });
  const shareUrls = () => LS.get("share_urls", []);
  /** Si rien n'est encore partagé, partage d'office tous les add-ons à lien (les seuls partageables) : donner l'accès à un compte suffit. */
  const autoShare = () => { if (shareUrls().length) return; const l = S.addons.filter((x) => /^https?:/.test(x.url)).map((x) => x.url); if (l.length) LS.set("share_urls", l); };
  /** Administrateur : publie la liste des add-ons qu'il partage (et sa clé TMDB). */
  async function publishShared() {
    try {
      if (!isAccountAdmin()) return;
      const urls = shareUrls();
      let list = S.addons.filter((a) => urls.includes(a.url) && a.manifest).map((a) => ({ url: a.url, manifest: a.manifest }));
      // Rien de coché (ou liste qui ne correspond plus à cet appareil) : on partage tous les add-ons à lien
      if (!list.length) list = S.addons.filter((a) => /^https?:/.test(a.url) && a.manifest).map((a) => ({ url: a.url, manifest: a.manifest }));
      await rpc("tvo_admin_set_shared", { p_token: acct().token, p_addons: list, p_tmdb: LS.get("share_tmdb", true) ? LS.get("tmdb_key", null) : null });
      if (!list.length) toast("Aucun add-on à lien sur cet appareil : rien à partager", 5000);
    } catch (err) { if (navigator.onLine) toast("Partage des add-ons impossible : " + (err && err.message || "erreur"), 6000); }
  }
  /** Compte de la famille : récupère les add-ons que l'administrateur lui partage (téléphone ; la TV fait pareil). */
  async function fetchShared() {
    try {
      const r = await rpc("tvo_shared_addons", { p_id: syncId() }) || { addons: [] };
      const next = { addons: Array.isArray(r.addons) ? r.addons.filter((a) => a && a.url && a.manifest) : [], tmdbKey: r.tmdbKey || null };
      if (JSON.stringify(next) === JSON.stringify(SHARED)) return;
      SHARED = next; LS.set("shared_addons", SHARED); cache.clear();
      if ($("#player").hidden && !/^#\/(sources|title)/.test(curHash())) route();
    } catch { /* hors ligne */ }
  }
  const saveLib = () => { if (S.profile) { LS.set("lib." + S.profile.id, S.lib); changed(); } };
  const saveProg = () => { if (S.profile) { LS.set("prog." + S.profile.id, S.prog); changed(); noteNext(); } };
  let syncTimer = null;
  // Synchro au plus toutes les 10 s, même pendant la lecture (la position arrive vite sur les autres appareils)
  function changed() { if (syncTimer) return; syncTimer = setTimeout(() => { syncTimer = null; syncNow(); }, 10000); }
  const inLib = (id) => S.lib.some((x) => x.id === id);
  function toggleLib(m) {
    const del = LS.get("libdel." + S.profile.id, {});
    if (inLib(m.id)) { S.lib = S.lib.filter((x) => x.id !== m.id); del[m.id] = Date.now(); }
    else { S.lib.unshift({ id: m.id, type: m.type, name: m.name, poster: m.poster, background: m.background, addedAt: Date.now() }); delete del[m.id]; }
    LS.set("libdel." + S.profile.id, del);
    saveLib();
  }
  const fraction = (p) => (p && p.duration > 0 ? Math.min(1, p.position / p.duration) : 0);
  // Vu : film ou épisode regardé à 90 % ou plus, quelle que soit sa durée. Il quitte alors « Continuer à regarder », profils Kids compris. Même règle sur la télé.
  const finished = (p) => fraction(p) >= 0.9;
  // Regardé jusqu'au générique : seule règle qui autorise à effacer un épisode téléchargé (jamais dès 90 %)
  const atCredits = (p) => fraction(p) >= 0.92 || (!!p && p.duration >= 20 * 60000 && p.position > 0 && p.duration - p.position <= 90000);
  const seenMovie = (id) => S.prog.some((p) => p.metaId === id && p.type === "movie" && finished(p));
  function saveProgress(p) {
    S.prog = [p, ...S.prog.filter((x) => x.videoId !== p.videoId)].slice(0, 400);
    saveProg();
  }
  /** Image d'une carte « Reprendre » : fond du titre, sinon celui de Ma liste, sinon image IMDb (metahub). */
  function contArt(x) {
    const li = S.lib.find((y) => y.id === x.metaId) || {};
    const mh = /^tt\d+$/.test(x.metaId) ? `https://images.metahub.space/background/medium/${x.metaId}/img` : "";
    return x.background || li.background || mh || x.poster || li.poster || "";
  }
  // ---- Titres commencés et pas terminés (décision de Denis, 29/12/2026) : ils restent dans « Continuer à regarder », dans « Ma liste »
  // et en tête des pages Films et Séries jusqu'à la fin, profils Kids compris. Mêmes règles sur la télé (Started.kt).
  // Épisode suivant d'une série entamée : position 0 et durée 0. Titre retiré à la main : position 0 et une durée.
  const begun = (p) => p.position >= 30000 || fraction(p) >= 0.02;
  /** Épisode suivant, pas encore vraiment commencé : pas de temps restant à afficher. */
  const isNextEp = (p) => !finished(p) && !begun(p);
  function continueWatching() {
    const ids = new Set(), seen = new Set(S.prog.filter(finished).map((p) => p.metaId));
    return [...S.prog].sort((a, b) => b.updatedAt - a.updatedAt)
      .filter((p) => (ids.has(p.metaId) ? false : ids.add(p.metaId)))
      .filter((p) => !kidsNow() || kidsKnown({ type: p.type, id: p.metaId }) === true) // Kids : 0 à 8 ans seulement
      .filter((p) => !finished(p) && (begun(p) || (p.type === "series" && seen.has(p.metaId) && (p.position > 0 || !p.duration))));
  }
  /** Progression d'un titre de Ma liste (ajouté depuis un catalogue : numéro TMDB, retrouvé par son nom). */
  const startedOf = (x, cont = continueWatching()) => cont.find((p) => p.metaId === x.id)
    || (/^tmdb:/.test(x.id) && cont.find((p) => !/^tmdb:/.test(p.metaId) && p.type === x.type && String(p.name || "").toLowerCase() === String(x.name || "").toLowerCase())) || null;
  /** Ma liste affichée : les titres ajoutés à la main, plus les titres commencés. Rien n'est écrit dans la liste enregistrée. */
  function myList(cont = continueWatching()) {
    const lib = myLib(), known = new Set(lib.map((x) => (startedOf(x, cont) || {}).metaId));
    const extra = cont.filter((p) => !known.has(p.metaId) && (p.type === "movie" || p.type === "series"))
      .map((p) => ({ id: p.metaId, type: p.type, name: p.name || "", poster: p.poster, background: p.background, addedAt: p.updatedAt }));
    return extra.length ? [...extra, ...lib].sort((a, b) => (b.addedAt || 0) - (a.addedAt || 0)) : [...lib];
  }
  /** Retire un titre commencé sans le marquer « Vu » ; les épisodes déjà vus le restent. */
  function removeStarted(metaId) {
    const mine = S.prog.filter((p) => p.metaId === metaId).sort((a, b) => b.updatedAt - a.updatedAt); if (!mine.length) return;
    const t = Date.now();
    S.prog = S.prog.map((p) => (p.metaId !== metaId || finished(p) ? p : { ...p, position: 0, duration: Math.max(1, p.duration || 0), updatedAt: p === mine[0] ? t : t - 1 }));
    saveProg();
  }
  const removedText = (id) => (continueWatching().some((p) => p.metaId === id) ? "Retiré. Il reste visible tant qu'il n'est pas terminé" : "Retiré de ta liste");
  /** Épisode à voir après « last » : le premier pas encore vu et déjà sorti, bonus exclus. Rien : la série est terminée (ou à jour). */
  function nextToWatch(episodes, last, prog, today) {
    const done = prog.filter((p) => p.metaId === last.metaId && finished(p)), seen = new Set(done.map((p) => p.videoId));
    const regular = episodes.filter((e) => (e.season || 0) > 0);
    const from = last.season === 0 ? done.filter((p) => (p.season || 0) > 0).sort((a, b) => b.updatedAt - a.updatedAt)[0] : last;
    let i = -1;
    if (from) {
      i = regular.findIndex((e) => e.id === from.videoId);
      if (i < 0) i = regular.findIndex((e) => e.season === from.season && e.episode === from.episode);
      if (i < 0) return null;
    }
    const n = regular.slice(i + 1).find((e) => !seen.has(e.id));
    return n && (!n.released || String(n.released).slice(0, 10) <= today) ? n : null;
  }
  /** Ancien bouton « Supprimer » de la télé : tout était marqué vu à la même seconde. Une série retirée ainsi ne revient pas. */
  const removedBefore = (last, since) => {
    if (last.updatedAt >= since || last.position !== last.duration) return false;
    const same = S.prog.filter((p) => p.metaId === last.metaId);
    return same.length === 1 || same.filter((p) => p.updatedAt === last.updatedAt).length > 1;
  };
  const NEXT = { timer: null, busy: false, again: false, wait: 30000, done: new Map() };
  /** Note l'épisode suivant des séries entamées, quel que soit le lecteur ; jamais pendant une vidéo. */
  function noteNext(ms = 400) { clearTimeout(NEXT.timer); NEXT.timer = setTimeout(fillNext, ms); }
  async function fillNext() {
    if (!S.profile) return;
    if (!$("#player").hidden) return noteNext(1500);
    if (NEXT.busy) { NEXT.again = true; return; }
    NEXT.busy = true; NEXT.again = false;
    const pid = S.profile.id, d = new Date(), today = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
    let since = LS.get("started_since", 0); if (!since) { since = Date.now(); LS.set("started_since", since); }
    let failed = false, wrote = false;
    try {
      const ids = new Set();
      const waiting = [...S.prog].sort((a, b) => b.updatedAt - a.updatedAt).filter((p) => (ids.has(p.metaId) ? false : ids.add(p.metaId)))
        .filter((p) => p.type === "series" && finished(p) && !removedBefore(p, since));
      for (const last of waiting) {
        if ((NEXT.done.get(last.videoId) || 0) > Date.now() - 6 * 36e5) continue;
        const m = await meta(last.type, last.metaId).catch(() => null);
        if (!S.profile || S.profile.id !== pid) return;
        if (!m || !m.episodes || !m.episodes.length) { failed = true; continue; }
        const n = nextToWatch(m.episodes, last, S.prog, today);
        if (!n) { NEXT.done.set(last.videoId, Date.now()); continue; }
        const old = S.prog.find((p) => p.videoId === n.id && p.position > 0); // déjà entamé : on garde sa position
        saveProgress(old ? { ...old, updatedAt: last.updatedAt + 1 }
          : { ...last, videoId: n.id, season: n.season, episode: n.episode, episodeTitle: n.title, position: 0, duration: 0, updatedAt: last.updatedAt + 1 });
        wrote = true;
      }
    } finally {
      NEXT.busy = false;
      if (NEXT.again) noteNext();
      else if (failed) { noteNext(NEXT.wait); NEXT.wait = Math.min(NEXT.wait * 2, 18e5); }
      else NEXT.wait = 30000;
    }
    // La page affichée montre la série tout de suite, sauf si on a déjà commencé à la faire défiler
    if (wrote && window.scrollY < 200 && $("#player").hidden && !document.querySelector(".nvm, .as-sheet") && ["", "#", "#/", "#/home", "#/movies", "#/series", "#/kids", "#/list"].includes(curHash())) route();
  }

  // ------------------------------------------------------------------ add-ons (protocole Stremio)
  const cache = new Map();
  const metaCache = new Map();

  async function getJson(url, timeout = 20000, headers = {}, cache = "default") {
    const ctl = new AbortController();
    const t = setTimeout(() => ctl.abort(), timeout);
    try {
      const r = await fetch(url, { signal: ctl.signal, cache, headers: { Accept: "application/json", ...headers } });
      if (!r.ok) throw new Error("HTTP " + r.status);
      const data = await r.json();
      return typeof data === "string" ? JSON.parse(data) : data;
    } finally { clearTimeout(t); }
  }


  // ------------------------------------------------------------------ TMDB (clé personnelle, synchronisée)
  const TMDB = {
    URL: "tmdb://fr", API: "https://api.themoviedb.org/3", IMG: "https://image.tmdb.org/t/p/",
    MOVIE: { Action: 28, Adventure: 12, Animation: 16, Comedy: 35, Crime: 80, Documentary: 99, Drama: 18, Family: 10751, Fantasy: 14,
      History: 36, Horror: 27, Mystery: 9648, Romance: 10749, "Sci-Fi": 878, Thriller: 53, War: 10752, Western: 37 },
    TV: { Action: 10759, Animation: 16, Comedy: 35, Crime: 80, Documentary: 99, Drama: 18, Family: 10751, Mystery: 9648, "Sci-Fi": 10765, War: 10768, Western: 37 },
  };
  // Clé TMDB : celle du compte, sinon celle partagée par l'administrateur
  const tmdbKey = () => LS.get("tmdb_key", null) || (SHARED.tmdbKey || null);
  // Relais TVO (clé TMDB gardée sur le serveur) : utilisé quand il n'y a pas de clé personnelle.
  const TMDB_PROXY = "https://vfxblubjsxwseacmslnu.supabase.co/functions/v1/tvo-tmdb";
  let proxyOk = LS.get("tmdb_proxy_ok", false);
  const tmdbOn = () => !!tmdbKey() || proxyOk;
  async function checkProxy() {
    try { const r = await fetch(`${TMDB_PROXY}?path=/configuration`); proxyOk = r.ok; } catch { /* hors ligne : garder l'état */ }
    LS.set("tmdb_proxy_ok", proxyOk); return proxyOk;
  }
  const tcat = (type, id, name, genres, search) => ({ type, id, name, extraRequired: [], extraSupported: [],
    extra: [...(genres ? [{ name: "genre", isRequired: false, options: Object.keys(genres) }] : []), ...(search ? [{ name: "search", isRequired: false, options: [] }] : []), { name: "skip", isRequired: false, options: [] }] });
  TMDB.addon = { url: TMDB.URL, manifest: { id: "tmdb", name: "TMDB", version: "3", description: "Catalogues, titres et résumés en français",
    types: ["movie", "series"], resources: [{ name: "catalog" }], idPrefixes: null, catalogs: [
      ...seasonCats(),
      tcat("movie", "latest", "Dernières sorties"), tcat("movie", "now_playing", "Au cinéma en ce moment"),
      tcat("movie", "recent_pop", "Nouveautés du moment"), tcat("movie", "trending", "Films tendance cette semaine"),
      tcat("movie", "popular", "Films populaires", TMDB.MOVIE, true),
      tcat("movie", "prov_8", "Nouveaux films sur Netflix"), tcat("movie", "prov_119", "Nouveaux films sur Prime Video"), tcat("movie", "prov_337", "Nouveautés Disney+"),
      tcat("series", "latest_tv", "Nouvelles séries du moment"), tcat("series", "trending", "Séries tendance cette semaine"),
      tcat("series", "on_the_air", "Séries en cours de diffusion"), tcat("series", "popular", "Séries populaires", TMDB.TV, true),
      tcat("series", "prov_8", "Nouvelles séries sur Netflix"), tcat("series", "prov_119", "Nouvelles séries sur Prime Video"),
      tcat("series", "prov_381", "Nouveautés Canal+"), tcat("series", "prov_350", "Nouveautés Apple TV+"),
      // Catalogues par mood (films et séries)
      // Page Kids (jamais mélangés au reste) : beaucoup de films récents, peu de séries
      tcat("movie", "kids_new", "Nouveautés pour les enfants"), tcat("movie", "kids", "Tous les films pour enfants"),
      tcat("movie", "kids_anim", "Films d'animation"), tcat("movie", "kids_fun", "Films pour rire"),
      tcat("movie", "kids_adv", "Films d'aventure"), tcat("movie", "kids_disney", "Films pour enfants sur Disney+"),
      tcat("movie", "kids_netflix", "Films pour enfants sur Netflix"), tcat("movie", "kids_prime", "Films pour enfants sur Prime Video"),
      tcat("series", "kids_tv", "Dessins animés"), tcat("series", "kids", "Toutes les séries pour enfants"), tcat("series", "kids_tiny", "Pour les tout-petits")] } };
  // Catalogues à jour sans réinstaller : liste publiée sur GitHub (docs/catalogs.json), lue en arrière-plan
  const REMOTE_URL = "https://raw.githubusercontent.com/mansstyle59/VOoTV/main/docs/catalogs.json";
  const REMOTE = {};
  /** Humeurs publiées en ligne (docs/catalogs.json, « moods ») : montrées en tuiles, pas en rangées. */
  let MOOD_CATS = [];
  // Ordre logique des catalogues (nouveautés d'abord, puis tendances, plateformes, genres, classiques) ; surchargeable par catalogs.json
  const DEFAULT_ORDER = ["ev:new", "ev:tv", "recent_pop", "latest_tv", "c_m_french", "c_s_crime", "c_m_top", "c_s_top", "c_m_psy", "c_s_french", "c_m_gems", "c_s_scifi", "c_m_true", "f_s_mini", "c_m_8090", "c_s_gems", "c_s_doc", "ev:old", "kids_new", "kids_tv", "kids_anim", "kids_tiny", "kids_disney", "kids_fun", "kids_adv", "kids_r_toprated", "c_m_box", "kids_netflix", "kids_prime", "kids"];
  let ORDER = DEFAULT_ORDER;
  /** Catalogues ouverts par une tuile, sans rangée à eux (ils font double emploi) ; surchargeable par catalogs.json (« norow »). */
  const DEFAULT_NOROW = ["c_m_box", "kids_netflix", "kids_prime", "kids"];
  let NOROW = DEFAULT_NOROW;
  const ADDON_ROWS = 3; // rangées d'add-ons par page, au plus (le reste s'ouvre depuis Découvrir)
  /** Rangées d'une page : sans les catalogues réservés aux tuiles, et pas plus de 3 rangées d'add-ons. Même règle sur la télé (pageRows). */
  const pageRows = (rows) => { let n = 0; return rows.filter((r) => (r.a.url === TMDB.URL ? !NOROW.includes(String(r.c.id)) : ++n <= ADDON_ROWS)); };
  /** Rang d'un catalogue : « type:id » puis « id » ; événements de saison : nouveautés en tête, classiques en fin ; genres en dernier. */
  function catRank(r) {
    if (r.extra && r.extra.genre) return 800;
    const id = String(r.c.id), t = r.c.type;
    let i = ORDER.indexOf(t + ":" + id); if (i < 0) i = ORDER.indexOf(id);
    if (i < 0 && id.startsWith("ev_")) i = ORDER.indexOf(id.endsWith("_old") ? "ev:old" : id.endsWith("_tv") ? "ev:tv" : "ev:new");
    return i < 0 ? 500 : i;
  }
  const smartSort = (rows) => rows.map((r, n) => [r, n]).sort((x, y) => catRank(x[0]) - catRank(y[0]) || x[1] - y[1]).map((x) => x[0]);
  const BASE_CATS = TMDB.addon.manifest.catalogs.slice();
  function applyRemote(o) {
    if (!o || !Array.isArray(o.catalogs)) return false;
    Object.keys(REMOTE).forEach((k) => delete REMOTE[k]);
    ORDER = Array.isArray(o.order) && o.order.length ? o.order : DEFAULT_ORDER;
    NOROW = Array.isArray(o.norow) ? o.norow : DEFAULT_NOROW;
    const hide = new Set(o.hide || []);
    const add = [];
    o.catalogs.forEach((c) => { if (c && c.id && c.type && c.name && c.path && !hide.has(c.id)) { REMOTE[c.id] = c; add.push(tcat(c.type, c.id, c.name)); } });
    MOOD_CATS = (Array.isArray(o.moods) ? o.moods : []).filter((c) => c && c.id && c.type && c.name && c.path);
    MOOD_CATS.forEach((c) => { REMOTE[c.id] = c; });
    TMDB.addon.manifest.catalogs = BASE_CATS.filter((c) => !hide.has(c.id) && !REMOTE[c.id]).concat(add);
    return true;
  }
  const expandParam = (v) => v === "{today}" ? today() : /^\{m:\d+\}$/.test(v) ? monthsAgo(Number(v.slice(3, -1))) : v;
  applyRemote(LS.get("remote_cats", null));
  async function refreshRemote() {
    try { const r = await fetch(REMOTE_URL, { cache: "no-store" }); if (!r.ok) return; const o = await r.json(); if (applyRemote(o)) LS.set("remote_cats", o); } catch {}
  }
  /** Add-ons vus par les catalogues : TMDB d'abord, catalogues Cinemeta masqués (Cinemeta garde les épisodes). */
  /** Administrateur : le profil marqué admin, sinon le premier profil. Il choisit les add-ons de chaque profil. */
  const isAdmin = (p) => !!p && (p.admin || (!S.profiles.some((x) => x.admin) && S.profiles[0] && S.profiles[0].id === p.id));
  /** Live TV n'apparaît que si un add-on de chaînes TV est installé (liste M3U, chaînes gratuites, add-on « tv »). */
  // Live TV et chaînes TV : retirés de TVO (non souhaités)
  const hasLive = () => false;
  const myAddons = () => { const off = (S.profile && S.profile.off) || [];
    const shared = (SHARED.addons || []).filter((x) => !S.addons.some((a) => a.url === x.url)).map((x) => ({ ...x, shared: true }));
    // a.off : interrupteur général de l'add-on (Réglages › Add-ons) — désactivé = jamais utilisé, pour aucun profil
    return cleanAddons([...S.addons.filter((a) => !a.off), ...shared].filter((a) => !off.includes(a.manifest.id))); };
  function catalogAddons() {
    if (S.profile && S.profile.kids) {
      // Profil enfant : seulement les catalogues jeunesse
      return [{ ...TMDB.addon, manifest: { ...TMDB.addon.manifest, catalogs: TMDB.addon.manifest.catalogs.filter((c) => String(c.id).startsWith("kids")) } }];
    }
    if (!tmdbOn()) return myAddons();
    return [TMDB.addon, ...myAddons().map((a) => (a.manifest.id === "com.linvo.cinemeta" ? { ...a, manifest: { ...a.manifest, catalogs: [] } } : a))];
  }
  async function tget(path, params = {}, key = tmdbKey(), keep = true) {
    if (!key) {
      const q = new URLSearchParams({ path, language: "fr-FR", ...params }).toString();
      const url = `${TMDB_PROXY}?${q}`;
      if (cache.has(url)) return cache.get(url);
      const d = await getJson(url, 15000); if (keep) cache.set(url, d); return d;
    }
    const bearer = key.startsWith("eyJ");
    const q = new URLSearchParams({ language: "fr-FR", ...params, ...(bearer ? {} : { api_key: key }) }).toString();
    const url = `${TMDB.API}${path}?${q}`;
    if (cache.has(url)) return cache.get(url);
    const d = await getJson(url, 15000, bearer ? { Authorization: "Bearer " + key } : {});
    if (keep) cache.set(url, d);
    return d;
  }
  /** Catalogues d'événements selon la date : Noël (jusqu'au 25 décembre) et Halloween seulement. */
  function seasonCats() {
    const d = new Date(), mo = d.getMonth() + 1, day = d.getDate();
    const ev = (mo === 12 && day <= 25) || (mo === 11 && day >= 15) ? ["christmas", "Noël"] : mo === 10 || (mo === 11 && day <= 2) ? ["halloween", "Halloween"]
      : null;
    if (!ev) return [];
    const base = [tcat("movie", `ev_${ev[0]}_new`, `Films de ${ev[1]} récents`), tcat("series", `ev_${ev[0]}_tv`, `Séries de ${ev[1]}`), tcat("movie", `ev_${ev[0]}_old`, `Classiques de ${ev[1]}`)];
    // Noël : 3 rangées seulement (tous les films, en famille, séries), comme sur la télé
    return ev[0] === "christmas" ? [tcat("movie", "ev_christmas_all", "Films de Noël"), tcat("movie", "ev_christmas_fam", "Noël en famille"), base[1]] : base;
  }
  /** Mots-clés TMDB d'un événement (plusieurs pour Noël : bien plus de films trouvés), réunis par « ou ». */
  const EVENT_KW = { christmas: ["christmas", "santa claus", "christmas eve", "christmas party", "christmas tree", "holiday season", "christmas spirit", "christmas present"] };
  async function eventKeywords(ev) { const ids = (await Promise.all((EVENT_KW[ev] || [ev]).map((q) => keywordId(q).catch(() => null)))).filter(Boolean); return ids.length ? [...new Set(ids)].join("|") : null; }
  const kwCache = {};
  async function keywordId(q) {
    if (kwCache[q]) return kwCache[q];
    const r = await tget("/search/keyword", { query: q });
    const hit = (r.results || []).find((k) => k.name.toLowerCase() === q) || (r.results || [])[0];
    return (kwCache[q] = hit ? String(hit.id) : null);
  }
  const monthsAgo = (n) => { const d = new Date(); d.setMonth(d.getMonth() - n); return d.toISOString().slice(0, 10); };
  const tkind = (t) => (t === "series" ? "tv" : "movie");
  const timg = (p, size) => (p ? TMDB.IMG + size + p : null);
  const rating = (v) => (v > 0 ? v.toFixed(1) : null);
  // ---- Titres mis en avant (rangées, Top 10, affiches du haut, tuiles). Même règle que la télé (Featured.kt), garder les deux identiques.
  const plain = (t) => String(t || "").toLowerCase().replace(/œ/g, "oe").normalize("NFD").replace(/\p{Mn}+/gu, "");
  const XMAS_NAME = /\b(noel|christmas|xmas|santa claus|santa clause|pole express|polar express|grinch|krampus)\b/;
  const XMAS_TEXT = /\b(noel|christmas)\b/;
  const ADULT_NAME = /\b(hentai|nukitashi|redo of healer|kaifuku jutsushi|interspecies reviewers|ishuzoku reviewers|yosuga no sora)\b/;
  const ADULT_TEXT = /\b(hentai|ecchi|erotique|erotic|pornographique)\b/;
  /** Période de Noël : du 15 novembre au 25 décembre. */
  const xmasTime = (d = new Date()) => (d.getMonth() === 11 && d.getDate() <= 25) || (d.getMonth() === 10 && d.getDate() >= 15);
  const gids = (o) => o.genre_ids || (o.genres || []).map((g) => g.id);
  const adultTitle = (o) => o.adult === true || ADULT_NAME.test(plain([o.title, o.name, o.original_title, o.original_name].join(" | "))) || (gids(o).includes(16) && ADULT_TEXT.test(plain(o.overview)));
  const xmasTitle = (o) => XMAS_NAME.test(plain([o.title, o.name, o.original_title, o.original_name].join(" | "))) || (gids(o).some((g) => [16, 10751, 10749, 10770].includes(g)) && XMAS_TEXT.test(plain(o.overview)));
  /** Titre resté dans sa langue : écriture étrangère, fiche sans résumé français, ou titre étranger identique à l'original et peu connu ici (La casa de papel reste). */
  function untranslated(o) {
    const name = o.title || o.name || "", lang = o.original_language || "fr";
    if (/[\u3040-\u30ff\u3400-\u9fff\uac00-\ud7af\u0600-\u06ff\u0400-\u04ff\u0e00-\u0e7f\u0900-\u097f]/.test(name)) return true;
    if (lang === "fr") return false;
    if (!String(o.overview || "").trim()) return true;
    return lang !== "en" && name === (o.original_title || o.original_name) && (o.vote_count || 0) < 1000;
  }
  const featured = (o) => !!o && !adultTitle(o) && !untranslated(o) && (xmasTime() || !xmasTitle(o));
  /** Carte d'add-on introuvable sur TMDB : même tri, avec le peu qu'on sait d'elle. */
  const featuredCard = (m) => { const t = plain(m.name + " | " + (m.description || "")); return !ADULT_NAME.test(t) && !ADULT_TEXT.test(t) && (xmasTime() || !XMAS_NAME.test(plain(m.name))); };
  /** Deux cartes du même titre : même nom, à un an près pour un film (une nouvelle version garde sa carte), quelle que soit la saison pour une série. */
  function seenTitles() {
    const ids = new Set(), names = new Map();
    const key = (m) => m.type + "|" + titleWords(cleanTitle(m.name)[0]).join(""), year = (m) => Number(String(m.releaseInfo || "").slice(0, 4)) || 0;
    return { has: (m) => ids.has(m.id) || (names.get(key(m)) || []).some((y) => m.type !== "movie" || !y || !year(m) || Math.abs(y - year(m)) <= 1),
      add: (m) => { ids.add(m.id); const k = key(m); names.set(k, [...(names.get(k) || []), year(m)]); } };
  }
  /** Saga d'un film d'après le début de son titre (« harry potter », « toy story ») : évite dix films de la même saga sur une page. */
  function sagaKey(m) {
    if (m.type !== "movie") return null;
    const w = titleWords(cleanTitle(m.name)[0]).filter((x) => !/^(\d+|i{2,3}|iv|vi{0,3}|chapitre|partie|volume|episode)$/.test(x)); if (!w.length) return null;
    return w.slice(0, w.length > 2 && ["de", "du", "des", "d", "en", "au", "aux", "sur", "dans", "pour", "sans", "est", "qui", "n", "s", "of", "in"].includes(w[1]) ? 3 : 2).join(" ");
  }
  function tpreview(o, type) {
    if (!o || !o.id) return null;
    const rev = Object.fromEntries(Object.entries(type === "series" ? TMDB.TV : TMDB.MOVIE).map(([k, v]) => [v, k]));
    const date = o.release_date || o.first_air_date || "";
    return { id: `tmdb:${type}:${o.id}`, type, name: o.title || o.name || "", poster: timg(o.poster_path, "w342"), background: timg(o.backdrop_path, "w780"),
      logo: null, description: o.overview || null, releaseInfo: date.slice(0, 4) || null, imdbRating: rating(o.vote_average), genres: (o.genre_ids || []).map((g) => rev[g]).filter(Boolean) };
  }
  // ---- Profil Kids : uniquement des titres pour les 0 à 8 ans (décision de Denis, 29/12/2026)
  /** Même règle que la télé (KidsRating.kt), garder les deux identiques. La classification américaine décide : G, TV-Y, TV-Y7, TV-G passent.
   *  Un classement français, anglais ou allemand au-dessus de 8 ans fait refuser. Sans classement américain : « tous publics » ailleurs ET genre Famille ou Enfants.
   *  Aucun classement connu : refusé. */
  function kidsRatingOk(us, others, genres) {
    if (!genres.some((g) => [16, 10751, 10762].includes(g)) || genres.some((g) => [27, 53, 10752, 10768].includes(g))) return false;
    const clean = (c) => String(c || "").trim().toUpperCase();
    const u = us.map(clean).filter((c) => !["", "NR", "UR", "NOT RATED", "UNRATED"].includes(c));
    if (u.some((c) => !["G", "TV-Y", "TV-Y7", "TV-Y7-FV", "TV-G"].includes(c))) return false;
    const ages = others.map(kidsAge).filter((a) => a != null);
    if (ages.some((a) => a > 8)) return false;
    return u.length > 0 || (ages.length > 0 && ages.every((a) => a < 8) && genres.some((g) => g === 10751 || g === 10762));
  }
  /** Âge minimal d'un classement étranger (même table que la télé, FamilySafe.age) ; null : pas de classement. */
  function kidsAge(cert) {
    const c = String(cert || "").trim().toUpperCase().replace(/^-/, "");
    if (["", "NR", "UR", "NOT RATED", "UNRATED"].includes(c)) return null;
    const t = { U: 0, TP: 0, ALL: 0, G: 0, "TV-Y": 0, "TV-G": 0, "TOUS PUBLICS": 0, "TV-Y7": 7, "TV-Y7-FV": 7, PG: 8, "TV-PG": 8, "12A": 12, "PG-13": 13, "TV-14": 14 };
    return c in t ? t[c] : /^\d+$/.test(c) ? Number(c) : 18;
  }
  /** Même décision à partir de la fiche TMDB (avec release_dates pour un film, content_ratings pour une série). */
  function kidsTitleOk(d, tv) {
    if (d.adult) return false;
    const by = {}; (((tv ? d.content_ratings : d.release_dates) || {}).results || []).forEach((c) => { by[c.iso_3166_1] = tv ? [c.rating] : (c.release_dates || []).map((x) => x.certification); });
    return kidsRatingOk(by.US || [], ["FR", "GB", "DE"].flatMap((c) => by[c] || []), (d.genres || []).map((g) => g.id));
  }
  /** Films classés « G » aux États-Unis, demandés directement à TMDB ; chaque titre est quand même vérifié ensuite. */
  const KIDS_G = { certification_country: "US", certification: "G" };
  const kidsNow = () => !!(S.profile && S.profile.kids);
  // Titres déjà vérifiés : [autorisé (1) ou non (0), jour]. Changer le nom si la règle change.
  const kidsSeen = LS.get("kids_ok_1", {});
  let kidsSaveT = 0;
  const kidsToday = () => Math.floor(Date.now() / 864e5);
  function kidsRemember(key, ok) {
    kidsSeen[key] = [ok ? 1 : 0, kidsToday()];
    clearTimeout(kidsSaveT);
    kidsSaveT = setTimeout(() => {
      const ks = Object.keys(kidsSeen);
      if (ks.length > 5000) ks.sort((a, b) => kidsSeen[a][1] - kidsSeen[b][1]).slice(0, ks.length - 4000).forEach((k) => delete kidsSeen[k]);
      LS.set("kids_ok_1", kidsSeen);
    }, 1500);
  }
  /** Verdict déjà connu, sans réseau (undefined : jamais vérifié). */
  const kidsKnown = (m) => { const v = kidsSeen[m.type + "/" + m.id]; return v && !!v[0]; };
  const kidsWait = new Map(), kidsQueue = []; let kidsBusy = 0;
  const kidsTurn = () => new Promise((res) => { if (kidsBusy < 10) { kidsBusy++; res(); } else kidsQueue.push(res); });
  const kidsDone = () => { const n = kidsQueue.shift(); if (n) n(); else kidsBusy--; };
  /** true : titre pour les 0-8 ans ; false : refusé ou classification inconnue ; null : pas de réponse (réseau), donc à cacher et à revérifier. */
  function kidsCheck(m) {
    if (!m || (m.type !== "movie" && m.type !== "series")) return Promise.resolve(false);
    const key = m.type + "/" + m.id, v = kidsSeen[key];
    // Un refus est revérifié plus tôt : la classification a pu être ajoutée depuis
    if (v && kidsToday() - v[1] < (v[0] ? 60 : 14)) return Promise.resolve(!!v[0]);
    const old = v ? !!v[0] : null;
    if (!tmdbOn()) return Promise.resolve(old);
    if (kidsWait.has(key)) return kidsWait.get(key);
    const k = tkind(m.type), tv = k === "tv";
    const p = (async () => {
      await kidsTurn();
      try {
        for (let n = 0; n < 2; n++) {
          try {
            let tid = null;
            if (m.id.startsWith("tmdb:")) tid = m.id.split(":")[2];
            else if (m.id.startsWith("tt")) { const f = await tget(`/find/${m.id.split(":")[0]}`, { external_source: "imdb_id" }, undefined, false); tid = (((tv ? f.tv_results : f.movie_results) || [])[0] || {}).id; }
            // Titre d'un add-on : retrouvé par son nom, sinon refusé (sans l'enregistrer, une panne donne la même réponse)
            else { const f = await tmdbFind(m.type, m.name, m.releaseInfo, false, true); if (!f) return false; tid = f.id; }
            const ok = !!tid && kidsTitleOk(await tget(`/${k}/${tid}`, { append_to_response: tv ? "content_ratings" : "release_dates" }, undefined, false), tv);
            kidsRemember(key, ok);
            return ok;
          } catch { if (!n) await new Promise((r) => setTimeout(r, 900)); }
        }
        return old;
      } finally { kidsDone(); kidsWait.delete(key); }
    })();
    kidsWait.set(key, p);
    return p;
  }
  /** Les titres autorisés, dans le même ordre ; « missed » : au moins un titre n'a pas pu être vérifié. */
  async function kidsSort(list) {
    const v = await Promise.all(list.map(kidsCheck));
    return { ok: list.filter((_, i) => v[i] === true), missed: v.includes(null) };
  }
  const filterKids = async (list) => (await kidsSort(list)).ok;
  /** Ma liste et reprises d'un profil enfant : vérifiées en arrière-plan ; « redraw » si l'affichage doit changer. Rien n'est effacé. */
  async function kidsWarm(redraw) {
    if (!kidsNow()) return;
    const all = [...S.lib.map((x) => ({ id: x.id, type: x.type, name: x.name })), ...[...S.prog, ...dlMine()].map((x) => ({ id: x.metaId, type: x.type, name: x.name }))];
    const sig = () => all.map((m) => (kidsKnown(m) ? 1 : 0)).join(""), before = sig();
    await filterKids(all);
    if (sig() !== before) redraw();
  }
  /** Ma liste telle qu'elle s'affiche : un profil enfant n'y voit que les titres pour les 0-8 ans. */
  const myLib = () => (kidsNow() ? S.lib.filter((x) => kidsKnown(x) === true) : S.lib);
  const kidsLists = new Map();
  /** Un catalogue TMDB pour les enfants : filtré, puis complété avec les pages suivantes pour rester rempli (30 titres par lot). */
  async function kidsCatalog(c, extra) {
    const { skip, ...base } = extra, from = Number(skip) || 0, want = from + 30;
    const key = c.type + "|" + c.id + "|" + JSON.stringify(base);
    let l = kidsLists.get(key);
    if (!l || Date.now() - l.t > 18e5) { l = { items: [], page: 0, done: false, t: Date.now(), run: Promise.resolve() }; kidsLists.set(key, l); }
    const job = l.run.then(async () => {
      let missed = false;
      // Six pages sans remplir la rangée : la suite n'apporterait presque rien
      for (let n = 0; l.items.length < want && !l.done; n++) {
        if (n === 6) { l.done = true; break; }
        const raw = await tmdbCatalog(c, { ...base, skip: l.page * 20 });
        if (!raw.length) { l.done = true; break; }
        const r = await kidsSort(raw); missed = missed || r.missed;
        r.ok.forEach((m) => { if (!l.items.some((x) => x.id === m.id)) l.items.push(m); }); l.page++;
      }
      if (missed) kidsLists.delete(key); // connexion hésitante : la liste sera refaite à la prochaine ouverture
      // Rien à montrer parce que les classifications n'ont pas pu être lues : c'est une panne, pas un catalogue vide
      if (missed && l.items.length <= from) throw new Error("classifications indisponibles");
      return l.items.slice(from, want);
    });
    l.run = job.catch(() => {});
    return job;
  }
  // « Similaires » : même règle que la télé (Similar.kt), garder les deux identiques
  function similarRank(kind, origin, rec, sim, kids) {
    const FAMILY = [10751, 10762], NOT_KIDS = [27, 53, 80, 10749, 10752, 10768], SHOWS = [10763, 10764, 10766, 10767];
    const weight = (g) => (g === 18 ? 0.5 : g === 35 || g === 10751 ? 0.7 : g === 16 ? 0.3 : 1);
    const ids = (o) => [...new Set(o.genre_ids || (o.genres || []).map((g) => g.id))];
    const year = (o) => Number(String(o.release_date || o.first_air_date || "").slice(0, 4)) || null;
    const og = ids(origin), total = og.reduce((n, g) => n + weight(g), 0);
    const forKids = og.includes(10762) || (og.includes(16) && og.includes(10751));
    const scored = [];
    const add = (list, fromRec) => list.forEach((c, i) => {
      const g = ids(c);
      if (c.media_type && c.media_type !== kind || (kind === "tv" ? !!c.title : !!c.name)) return; // jamais un film pour une série, ni l'inverse
      if (String(c.id) === String(origin.id) || c.adult === true || !c.poster_path) return;
      if ((kids || forKids) && !g.some((x) => FAMILY.includes(x))) return;
      if (kids && g.some((x) => NOT_KIDS.includes(x))) return;
      if (g.includes(16) !== og.includes(16) || g.includes(99) !== og.includes(99)) return;
      if (g.includes(27) !== og.includes(27)) return; // horreur avec horreur seulement
      if (og.includes(35) && !g.includes(35)) return; // une comédie appelle une comédie
      if (g.includes(10751) && og.some((x) => [27, 53, 80, 10752, 10768].includes(x))) return; // pas de film de famille après un titre sombre
      if (g.some((x) => SHOWS.includes(x) && !og.includes(x))) return;
      const share = total === 0 ? 0 : og.filter((x) => g.includes(x)).reduce((n, x) => n + weight(x), 0) / total;
      if (total > 0 && share < (fromRec ? 0.34 : 0.6)) return;
      if (!fromRec && (total === 0 || (c.vote_count || 0) < 50)) return;
      let score = (fromRec ? 1 : 0.4) + 1.5 * share - 0.1 * g.filter((x) => !og.includes(x)).length - 0.005 * i;
      if (c.original_language === origin.original_language) score += 0.3;
      const a = year(origin), b = year(c);
      if (a && b) score += 0.2 * (1 - Math.min(Math.abs(a - b), 20) / 20);
      scored.push([score, c, share]);
    });
    add(rec, true);
    add(sim, false);
    const seen = new Set();
    return scored.sort((x, y) => y[0] - x[0]).filter((x) => !seen.has(x[1].id) && seen.add(x[1].id)).slice(0, kids ? 40 : 30);
  }
  // Mots-clés techniques ou trop vagues : ils ne disent rien de l'ambiance
  const DULL_KEYWORDS = /credits? ?(scene|stinger)|stinger|based on|woman director|sequel|prequel|remake|reboot|spin.?off|imax|3d|anthology|miniseries|cartoon|live action|new york|los angeles|london|california|paris|usa/i;
  async function keywordsOf(kind, id) {
    const d = await tget(`/${kind}/${id}/keywords`);
    return new Set((d.keywords || d.results || []).filter((k) => !DULL_KEYWORDS.test(k.name || "")).map((k) => k.id));
  }
  /** Deuxième tri, sur les thèmes (mots-clés TMDB) : sans thème commun, il faut presque les mêmes genres. */
  function similarThemes(kind, origin, scored, own, themes, kids) {
    const og = (origin.genres || []).map((g) => g.id), wide = kind === "tv" && og.includes(10765); // « Science-fiction et fantastique » mélange sorciers et vaisseaux
    return scored.map(([score, c, share], i) => {
      const k = themes[i], common = k ? [...own].filter((x) => k.has(x)).length : 0, known = own.size > 1 && k && k.size > 0;
      const funny = (c.genre_ids || []).includes(35) && !og.includes(35); // une comédie ne suit un titre sérieux que si le sujet est le même
      const dark = (c.genre_ids || []).some((g) => [27, 53, 80, 10752, 10768].includes(g) && !og.includes(g));
      const more = (c.genre_ids || []).some((g) => !og.includes(g)); // un genre de plus sans thème commun : une autre ambiance
      const ok = !known ? share >= 0.6 && !funny && !dark : common >= (funny || (share < 0.5 && og.length) ? 2 : 1) || (share >= 0.8 && !wide && !more);
      return ok ? [score + 0.3 * Math.min(common, 4), c] : null;
    }).filter(Boolean).sort((x, y) => y[0] - x[0]).map((x) => x[1]).slice(0, kids ? 40 : 20); // Kids : beaucoup seront refusés ensuite par kidsRatingOk
  }
  async function similarTitles(kind, id, kids) {
    const list = async (path) => (await Promise.all([1, 2].map((n) => tget(`/${kind}/${id}/${path}`, { page: String(n) }).then((r) => r.results || []).catch(() => [])))).flat();
    const [origin, rec, sim, own] = await Promise.all([tget(`/${kind}/${id}`), list("recommendations"), list("similar"), keywordsOf(kind, id).catch(() => new Set())]);
    const scored = similarRank(kind, origin, rec, sim, kids);
    const themes = own.size > 1 ? await Promise.all(scored.map((x) => keywordsOf(kind, x[1].id).catch(() => null))) : [];
    return similarThemes(kind, origin, scored, own, themes, kids);
  }
  async function tmdbCatalog(c, extra) {
    const k = tkind(c.type), page = String(Math.floor((Number(extra.skip) || 0) / 20) + 1);
    const g = extra.genre && (c.type === "series" ? TMDB.TV : TMDB.MOVIE)[extra.genre];
    const d = extra.search ? await tget(`/search/${k}`, { query: extra.search, page })
      : REMOTE[c.id] ? await tget("/" + REMOTE[c.id].path, { ...Object.fromEntries(Object.entries(REMOTE[c.id].params || {}).map(([x, v]) => [x, expandParam(String(v))])), page })
      // Profil enfant : le genre est croisé avec « Famille » (films) ou « Enfants » (séries), genres adultes exclus (comme sur la télé)
      : g && extra.kids === "1" ? await tget(`/discover/${k}`, { with_genres: (g === 10751 || g === 10762) ? String(g) : k === "tv" ? `${g},10762` : `${g},10751`,
          without_genres: "27,53,80,10749,10752", sort_by: "popularity.desc", page, "vote_count.gte": "10", ...(k === "movie" ? KIDS_G : {}) })
      : g ? await tget(`/discover/${k}`, { with_genres: g, sort_by: "popularity.desc", page, "vote_count.gte": "50" })
      : c.id === "trending" ? await tget(`/trending/${k}/week`, { page })
      : c.id === "now_playing" ? await tget("/movie/now_playing", { page, region: "FR" })
      : c.id === "upcoming" ? await tget("/movie/upcoming", { page, region: "FR" })
      : c.id === "kids" ? await tget(`/discover/${k}`, k === "tv" ? { page, with_genres: "10762", sort_by: "popularity.desc", "vote_count.gte": "5" }
          : { page, with_genres: "10751", without_genres: "27,53,80", sort_by: "popularity.desc", "primary_release_date.lte": today(), "vote_count.gte": "30", ...KIDS_G })
      : c.id === "kids_new" ? await tget("/discover/movie", { page, with_genres: "10751|16", without_genres: "27,53,80,10749", sort_by: "popularity.desc", "primary_release_date.gte": monthsAgo(36), "primary_release_date.lte": today(), "vote_count.gte": "15", ...KIDS_G })
      : c.id === "kids_anim" ? await tget("/discover/movie", { page, with_genres: "16", without_genres: "27,53,80,10749", sort_by: "popularity.desc", "primary_release_date.lte": today(), "vote_count.gte": "30", ...KIDS_G })
      : c.id === "kids_fun" ? await tget("/discover/movie", { page, with_genres: "35,10751", without_genres: "27,53,80", sort_by: "popularity.desc", "primary_release_date.lte": today(), "vote_count.gte": "20", ...KIDS_G })
      : c.id === "kids_adv" ? await tget("/discover/movie", { page, with_genres: "12,10751", without_genres: "27,53,80,10749", sort_by: "popularity.desc", "primary_release_date.lte": today(), "vote_count.gte": "20", ...KIDS_G })
      : c.id === "kids_tiny" ? await tget("/discover/tv", { page, with_networks: "281|35", without_genres: "18,10768", sort_by: "popularity.desc", "first_air_date.lte": today(), "vote_count.gte": "3" })
      : c.id === "kids_tv" ? await tget("/discover/tv", { page, with_genres: "16,10762", without_genres: "18,10768", sort_by: "popularity.desc", "first_air_date.lte": today(), "vote_count.gte": "10" })
      : c.id.startsWith("kids_") && ["disney", "netflix", "prime"].includes(c.id.slice(5)) ? await tget("/discover/movie", { page, watch_region: "FR", with_watch_providers: { disney: "337", netflix: "8", prime: "119" }[c.id.slice(5)], with_watch_monetization_types: "flatrate",
          with_genres: "10751|16", without_genres: "27,53,80,10749", sort_by: "popularity.desc", "primary_release_date.lte": today(), "vote_count.gte": "20", ...KIDS_G })
      : c.id === "recent_pop" ? await tget("/discover/movie", { page, region: "FR", sort_by: "popularity.desc", "primary_release_date.gte": monthsAgo(8), "primary_release_date.lte": today(), "vote_count.gte": "40" })
      // /tv/popular est envahi de plateaux et de feuilletons quotidiens
      : c.id === "popular" && k === "tv" ? await tget("/discover/tv", { page, sort_by: "popularity.desc", without_genres: "10763,10764,10766,10767", "vote_count.gte": "100" })
      : c.id === "latest_tv" ? await tget("/discover/tv", { page, sort_by: "popularity.desc", without_genres: "10763,10764,10766,10767", "first_air_date.gte": monthsAgo(8), "first_air_date.lte": today(), "vote_count.gte": "15" })
      : c.id.startsWith("ev_") ? await (async () => { const [, q, kind] = c.id.split("_"); const kw = await eventKeywords(q); if (!kw) return { results: [] };
          const now = today();
          // Rangées d'événement : 3 pages TMDB par chargement (~60 titres au lieu de 20)
          const p0 = Math.floor((Number(extra.skip) || 0) / 60) * 3 + 1;
          const tget3 = async (path, prm) => { const r = await Promise.all([0, 1, 2].map((i) => tget(path, { ...prm, page: String(p0 + i) }).catch(() => ({ results: [] }))));
            const seen = new Set(); return { results: r.flatMap((x) => x.results || []).filter((o) => !seen.has(o.id) && seen.add(o.id)) }; };
          if (kind === "tv") return tget3("/discover/tv", { with_keywords: kw, sort_by: "popularity.desc", "first_air_date.lte": now, "vote_count.gte": "1" });
          if (kind === "all") return tget3("/discover/movie", { with_keywords: kw, sort_by: "popularity.desc", "primary_release_date.lte": now, "vote_count.gte": "5" });
          if (kind === "fam") return tget3("/discover/movie", { with_keywords: kw, with_genres: "10751|16", without_genres: "27,53", sort_by: "popularity.desc", "primary_release_date.lte": now, "vote_count.gte": "3" });
          if (kind === "tvm") return tget3("/discover/movie", { with_keywords: kw, with_genres: "10770", sort_by: "popularity.desc", "primary_release_date.lte": now, "vote_count.gte": "1" });
          if (kind === "new") return tget3("/discover/movie", { with_keywords: kw, sort_by: "primary_release_date.desc", "primary_release_date.lte": now, "primary_release_date.gte": monthsAgo(60), "vote_count.gte": "2" });
          return tget3("/discover/movie", { with_keywords: kw, sort_by: "vote_average.desc", "primary_release_date.lte": now, "vote_count.gte": "80" }); })()
      : c.id === "latest" ? await tget("/discover/movie", { page, region: "FR", sort_by: "primary_release_date.desc", "primary_release_date.lte": today(), "vote_count.gte": "100", with_release_type: "3|4|6" })
      : c.id.startsWith("pv_") ? await (async () => { const [, pid, sort, genre] = c.id.split("_");
          return tget(`/discover/${k}`, { page, watch_region: "FR", with_watch_providers: pid, with_watch_monetization_types: "flatrate", ...(genre ? { with_genres: genre } : {}),
            sort_by: sort === "new" ? (k === "tv" ? "first_air_date.desc" : "primary_release_date.desc") : sort === "top" ? "vote_average.desc" : "popularity.desc",
            [k === "tv" ? "first_air_date.lte" : "primary_release_date.lte"]: today(), "vote_count.gte": sort === "top" ? "200" : "5" }); })()
      : /^(comp|net|gen)_/.test(c.id) ? await tget(`/discover/${k}`, { ...(pageParams(c.id, k) || { with_genres: "-1" }), page })
      : c.id.startsWith("prov_") ? await tget(`/discover/${k}`, { page, watch_region: "FR", with_watch_providers: c.id.slice(5), with_watch_monetization_types: "flatrate",
          sort_by: k === "tv" ? "first_air_date.desc" : "primary_release_date.desc", [k === "tv" ? "first_air_date.lte" : "primary_release_date.lte"]: today(), "vote_count.gte": "5" })
      : await tget(`/${k}/${c.id}`, { page });
    // Une recherche ou une rangée de fête montre tout ; ailleurs, seulement les titres qui peuvent être mis en avant
    const free = extra.search || c.id.startsWith("ev_");
    return (d.results || []).filter((o) => free || featured(o)).map((o) => tpreview(o, c.type)).filter(Boolean);
  }
  /** Pages Studio (comp_12), Chaîne (net_213), Plateforme (prov_8) et Catégorie (gen_Action) : même logique et mêmes tris que sur la télé
   *  (_pop, _new, _top, puis un genre en option). Null si la catégorie n'existe pas pour ce type. */
  const pageParams = (id, k) => {
    const [kd, v, how, g] = id.split("_"), dt = k === "tv" ? "first_air_date" : "primary_release_date";
    const gen = kd === "gen" ? (k === "tv" ? TMDB.TV : TMDB.MOVIE)[v] : 0; if (kd === "gen" && !gen) return null;
    const genres = [gen, g].filter(Boolean).join(",");
    return { ...(kd === "net" ? { with_networks: v } : kd === "comp" ? { with_companies: v } : kd === "prov" ? { watch_region: "FR", with_watch_providers: v, with_watch_monetization_types: "flatrate" } : {}),
      ...(genres ? { with_genres: genres } : {}), [dt + ".lte"]: today(), sort_by: how === "new" ? dt + ".desc" : how === "top" ? "vote_average.desc" : "popularity.desc",
      "vote_count.gte": how === "top" ? (kd === "gen" ? "500" : "150") : kd === "gen" ? "20" : kd === "prov" ? "5" : "3" };
  };
  const FR_MONTHS = ["janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre"];
  const frDate = (d) => { const p = String(d || "").split("-").map(Number); return p.length === 3 && p[1] >= 1 && p[1] <= 12 ? `${p[2] === 1 ? "1er" : p[2]} ${FR_MONTHS[p[1] - 1]} ${p[0]}` : null; };
  /** Page d'un acteur ou d'une actrice : mêmes règles que la télé (Tmdb.person). */
  async function tmdbPerson(id) {
    const d = await tget(`/person/${id}`, { append_to_response: "combined_credits" });
    const cc = d.combined_credits || {}, kids = !!(S.profile && S.profile.kids), now = today();
    // Présence en tant que soi-même (plateaux, cérémonies), images d'archives, talk-shows et journaux : pas un rôle
    const notRole = /\b(self|himself|herself|themselves|archive|lui-même|elle-même)\b/i;
    const conv = (o) => {
      const type = o.media_type === "tv" ? "series" : o.media_type === "movie" ? "movie" : null, g = o.genre_ids || [];
      if (!type || notRole.test(o.character || "") || o.job === "Thanks" || g.includes(10767) || g.includes(10763) || (type === "series" && o.episode_count < 2)) return null;
      if (kids && (!g.some((x) => x === 16 || x === 10751 || x === 10762) || g.includes(27))) return null;
      const m = tpreview(o, type); if (!m || !m.poster) return null;
      const v = o.vote_count || 0;
      return { o, m, date: o.release_date || o.first_air_date || "", votes: v,
        weight: type === "series" ? v * 2 * Math.min(10, o.episode_count || 10) / 10 : v / (1 + (o.order || 0) * .25) }; // très vu, et où la personne compte
    };
    const uniq = (l) => { const k = new Set(); return l.filter((c) => !k.has(c.m.id) && k.add(c.m.id)); };
    let cast = (cc.cast || []).map(conv).filter(Boolean), crew = (cc.crew || []).map(conv).filter(Boolean);
    if (kids) { const ok = new Set((await filterKids(uniq([...cast, ...crew]).map((c) => c.m))).map((m) => m.id)); cast = cast.filter((c) => ok.has(c.m.id)); crew = crew.filter((c) => ok.has(c.m.id)); }
    const made = crew.filter((c) => ["Director", "Writer", "Screenplay", "Creator"].includes(c.o.job));
    const all = uniq([...cast, ...crew]).sort((x, y) => (y.o.popularity || 0) - (x.o.popularity || 0));
    const out = all.filter((c) => !(c.date > now)), later = all.filter((c) => c.date > now).sort((x, y) => (x.date < y.date ? -1 : 1));
    const dept = d.known_for_department;
    const known = uniq((dept === "Directing" || dept === "Writing" ? [...made, ...cast] : cast).filter((c) => c.date && c.date <= now && c.votes > 0).sort((x, y) => y.weight - x.weight)).slice(0, 12);
    const roles = new Map();
    cast.forEach((c) => { const r = String(c.o.character || "").replace(/\((uncredited|credit only)\)/ig, "").replace("(voice)", "(voix)").trim(); if (r && !roles.has(c.m.id)) roles.set(c.m.id, r); });
    let bio = d.biography || ""; // français uniquement : TMDB, sinon Wikipédia FR, jamais d'anglais
    if (!bio && d.name) { try {
      const os = await (await fetch("https://fr.wikipedia.org/w/api.php?action=opensearch&limit=1&namespace=0&format=json&origin=*&search=" + encodeURIComponent(d.name))).json();
      const title = os && os[1] && os[1][0];
      const norm = (x) => new Set(String(x).toLowerCase().replace(/[^a-zà-ÿ ]/g, "").split(" ").filter((w) => w.length > 2));
      if (title && [...norm(title)].some((w) => norm(d.name).has(w))) {
        const sum = await (await fetch("https://fr.wikipedia.org/api/rest_v1/page/summary/" + encodeURIComponent(title.replace(/ /g, "_")))).json();
        if (sum && sum.type !== "disambiguation" && sum.extract) bio = sum.extract;
      }
    } catch {} }
    const f = d.gender === 1, e = f ? "e" : d.gender === 2 ? "" : "(e)";
    const job = { Acting: (f ? "Actrice" : "Acteur") + (crew.some((c) => c.o.job === "Director") ? (f ? " et réalisatrice" : " et réalisateur") : ""),
      Directing: f ? "Réalisatrice" : "Réalisateur", Writing: "Scénariste", Production: f ? "Productrice" : "Producteur" }[dept] || "";
    const end = d.deathday || now, bd = /^\d{4}-\d\d-\d\d$/.test(d.birthday || "") ? d.birthday : null;
    const age = bd ? +end.slice(0, 4) - +bd.slice(0, 4) - (end.slice(5) < bd.slice(5) ? 1 : 0) : null;
    const facts = [age != null && !d.deathday && `${age} ans`, bd && `Né${e} le ${frDate(bd)}`, frDate(d.deathday) && `Décédé${e} le ${frDate(d.deathday)}${age != null ? ` à ${age} ans` : ""}`, d.place_of_birth].filter(Boolean);
    const knownFor = known.map((c) => c.m), works = out.map((c) => c.m);
    return { id: String(id), name: d.name || "", photo: timg(d.profile_path, "h632"), bio, job, facts, works, knownFor, roles, directed: new Set(made.map((c) => c.m.id)),
      soon: later.map((c) => ({ ...c.m, when: frDate(c.date) || c.m.releaseInfo, imdbRating: null })), backdrop: ([...knownFor, ...works].find((m) => m.background) || {}).background || null };
  }
  /** Partenaires de jeu les plus fréquents, lus dans le générique des titres les plus connus. */
  async function personPartners(p) {
    const by = new Map();
    const casts = await Promise.all(p.knownFor.slice(0, 8).map((m) => tget(`/${tkind(m.type)}/${m.id.split(":")[2]}/credits`).then((c) => [m, (c.cast || []).slice(0, 10)]).catch(() => [m, []])));
    casts.forEach(([m, l]) => l.forEach((o, i) => { if (!o.id || String(o.id) === p.id || !o.profile_path) return;
      const x = by.get(o.id); if (x) { x.n++; x.i = Math.min(x.i, i); } else by.set(o.id, { id: o.id, name: o.name, photo: o.profile_path, n: 1, i, t: m.name }); }));
    return [...by.values()].sort((a, b) => b.n - a.n || a.i - b.i).slice(0, 14);
  }
  async function tmdbImdb(id) {
    const [, type, tid] = id.split(":");
    try { return (await tget(`/${tkind(type)}/${tid}/external_ids`)).imdb_id || null; } catch { return null; }
  }
  // Fanart.tv via le relais Supabase (clé côté serveur) : logos, affiches et fonds HD. Jamais bloquant.
  const fanartKey = () => LS.get("fanart_key", null);
  // Complétude : images Metahub (sans clé, par id IMDb) + Cinemeta/TVmaze pour synopsis et infos manquants
  const mhImg = (kind, id) => (/^tt\d+$/.test(id || "") ? `https://images.metahub.space/${kind}/medium/${id}/img` : null);
  const quickJson = (u) => { const c = new AbortController(); const to = setTimeout(() => c.abort(), 3000); return fetch(u, { signal: c.signal }).then((r) => (r.ok ? r.json() : null)).catch(() => null).finally(() => clearTimeout(to)); };
  async function completeMeta(type, m) {
    try {
      const id = m.id || "";
      if (!/^tt\d+$/.test(id)) return m;
      m.poster = m.poster || mhImg("poster", id); m.background = m.background || mhImg("background", id); m.logo = m.logo || mhImg("logo", id);
      const noList = (l) => !(l && l.length);
      if (!m.description || noList(m.genres) || !m.runtime || !m.releaseInfo || noList(m.cast)) {
        const ci = await quickJson(`https://v3-cinemeta.strem.io/meta/${type}/${id}.json`); const o = ci && ci.meta;
        if (o) {
          m.description = m.description || o.description || null; if (noList(m.genres)) m.genres = o.genres || [];
          m.runtime = m.runtime || o.runtime || null; m.releaseInfo = m.releaseInfo || o.releaseInfo || null;
          if (noList(m.cast)) m.cast = (o.cast || []).slice(0, 6); if (noList(m.director)) m.director = o.director || [];
          m.imdbRating = m.imdbRating || o.imdbRating || null;
        }
        if (!m.description && type === "series") {
          const tv = await quickJson(`https://api.tvmaze.com/lookup/shows?imdb=${id}`);
          if (tv) { m.description = (tv.summary || "").replace(/<[^>]*>/g, "").trim() || null; m.poster = m.poster || (tv.image && (tv.image.original || tv.image.medium)) || null; }
        }
      }
    } catch (e) {}
    return m;
  }
  // Une image cassée (404) est remplacée par celle de Metahub avant d'être retirée
  document.addEventListener("error", (e) => {
    const im = e.target; if (!im || im.tagName !== "IMG" || im.dataset.fb) return;
    const host = im.closest("[data-open]"); if (!host) return;
    const id = (host.dataset.open || "").split("|")[1]; const u = mhImg(im.closest(".poster,.pimg") ? "poster" : "background", id);
    if (!u) return; im.dataset.fb = "1"; e.stopPropagation(); im.src = u;
  }, true);
  const FANART_CACHE = new Map();
  function fanartGet(type, id, tvdb) {
    const key = type + ":" + id; if (FANART_CACHE.has(key)) return FANART_CACHE.get(key);
    const ctl = new AbortController(); const to = setTimeout(() => ctl.abort(), 2500);
    const p = fetch(`${TMDB_PROXY.replace("tvo-tmdb", "tvo-fanart")}?type=${encodeURIComponent(type)}&id=${encodeURIComponent(id)}${fanartKey() ? "&key=" + encodeURIComponent(fanartKey()) : ""}${tvdb ? "&tvdb=" + encodeURIComponent(tvdb) : ""}`, { signal: ctl.signal })
      .then((r) => (r.ok ? r.json() : null)).then((j) => (j && !j.error ? j : null)).catch(() => null).finally(() => clearTimeout(to));
    FANART_CACHE.set(key, p); return p;
  }
  /** Titre d'un add-on (ex. French Stream) retrouvé sur TMDB par son nom et son année. Même règle que la télé (TitleMatch.kt) :
   *  le titre (ou le titre original) doit correspondre ; dans le doute, rien, et l'affiche de l'add-on reste. */
  function cleanTitle(name, year) {
    const y = (String(year || "").match(/(19|20)\d{2}/) || [])[0] || (String(name).match(/[[(]\s*((?:19|20)\d{2})[^\])]*[\])]/) || [])[1];
    const t = String(name)
      .replace(/\[[^\]]*\]|\((?:[^)]*(?:19|20)\d{2}[^)]*|\s*(?:vf|vff|vfq|vostfr|vost|vo|multi|french|truefrench|hd|4k)\s*)\)/gi, " ")
      .replace(/\s*[-–:|]?\s*\b(?:saison\s*\d+|season\s*\d+|s\d{1,2}(?:e\d{1,3})?)\b.*$/i, "")
      .replace(/(?:\s*[-–|]?\s*\b(?:vf|vff|vfq|vostfr|vost|multi|french|truefrench|fullhd|hdrip|webrip|web-dl|bdrip|dvdrip|hdcam|1080p|720p|2160p))+\s*$/i, "")
      .replace(/\s+/g, " ").trim().replace(/^[-–|:]+|[-–|:]+$/g, "").trim();
    return [t || String(name).trim(), y ? Number(y) : null];
  }
  const ARTICLES = ["le", "la", "les", "l", "un", "une", "the", "a", "an", "et", "and"];
  const titleWords = (s) => String(s).toLowerCase().replace(/œ/g, "oe").replace(/æ/g, "ae").normalize("NFD").replace(/\p{Mn}+/gu, "")
    .split(/[^\p{L}\p{N}]+/u).filter((w) => w && !ARTICLES.includes(w));
  function pickMatch(results, title, year, tv, recent, hasPoster, now) {
    const q = titleWords(title); if (!q.length) return null;
    const key = q.join("");
    const yearOf = (o) => Number(String(o.release_date || o.first_air_date || "").slice(0, 4)) || null;
    const names = (o) => [o.title, o.name, o.original_title, o.original_name].filter(Boolean).map(titleWords);
    // Une série porte parfois l'année de sa saison : elle peut avoir commencé avant
    const yearOk = (o) => !year || (yearOf(o) !== null && (tv ? yearOf(o) <= year + 1 : Math.abs(yearOf(o) - year) <= 1));
    const usable = results.filter((o) => o.poster_path && yearOk(o));
    let found = usable.filter((o) => names(o).some((n) => n.join("") === key));
    if (!found.length && year) {
      // Sous-titre en plus ou en moins, seulement avec la même année et un début de titre presque complet
      found = usable.filter((o) => yearOf(o) === year && names(o).some((n) => {
        const [short, long] = n.length < q.length ? [n, q] : [q, n];
        return short.length > 0 && short.every((w, i) => long[i] === w) && short.join("").length * 10 >= long.join("").length * 6;
      }));
      if (found.length > 1) return null;
    }
    if (!found.length) return null;
    const pop = (o) => o.popularity || 0;
    if (year) return found.sort((a, b) => Math.abs(yearOf(a) - year) - Math.abs(yearOf(b) - year) || pop(b) - pop(a))[0];
    if (recent) { const r = found.filter((o) => (yearOf(o) || 0) >= now - 1); if (r.length === 1) return r[0]; }
    found.sort((a, b) => pop(b) - pop(a));
    // Plusieurs titres du même nom et aucun qui domine nettement : on garde l'affiche de l'add-on
    if (found.length > 1 && hasPoster && pop(found[0]) < 5 * pop(found[1])) return null;
    return found[0];
  }
  const tfindCache = new Map();
  function tmdbFind(type, name, year, recent = false, hasPoster = false) {
    if (!tmdbOn() || !name) return Promise.resolve(null);
    const [title, y] = cleanTitle(name, year);
    const key = `${type}|${title}|${y}|${recent}|${hasPoster}`;
    if (tfindCache.has(key)) return tfindCache.get(key);
    const k = tkind(type), now = new Date().getFullYear();
    const p = (async () => {
      let failed = false;
      // Année d'abord, puis sans l'année, puis en anglais (titre international d'un film étranger)
      for (const params of [y ? { [k === "tv" ? "first_air_date_year" : "year"]: String(y) } : null, {}, { language: "en-US" }]) {
        if (!params) continue;
        const r = await tget(`/search/${k}`, { query: title, ...params }).then((d) => d.results || []).catch(() => { failed = true; return []; });
        const o = pickMatch(r, title, y, k === "tv", recent, hasPoster, now);
        if (o) return { id: String(o.id), poster: timg(o.poster_path, "w342"), o: params.language ? null : o };
      }
      // Une panne réseau n'est pas un « introuvable » : on réessaiera
      if (failed) tfindCache.delete(key);
      return null;
    })();
    tfindCache.set(key, p);
    return p;
  }
  /** Cartes d'un catalogue d'add-on. Titre retrouvé sûrement sur TMDB : l'affiche ET le nom français viennent de la même fiche,
   *  jamais l'une sans l'autre. Sinon, l'affiche et le nom de l'add-on. Contenus adultes, Noël hors saison et doublons retirés. */
  async function matchCards(list, recent, all) {
    const out = new Map();
    if (tmdbOn()) {
      const todo = list.filter((m) => /^(movie|series)$/.test(m.type));
      let next = 0, late = false;
      const one = async (m) => {
        const k = tkind(m.type), details = (id) => tget(`/${k}/${id}`).catch(() => null);
        let hit = null;
        if (m.id.startsWith("tmdb:")) hit = await details(m.id.split(":").pop());
        else if (m.id.startsWith("tt")) hit = await tget(`/find/${m.id.split(":")[0]}`, { external_source: "imdb_id" }).then((f) => ((k === "tv" ? f.tv_results : f.movie_results) || [])[0]).catch(() => null);
        if (!hit) { const f = await tmdbFind(m.type, m.name, m.releaseInfo, recent, !!m.poster); if (f) hit = f.o || await details(f.id); }
        if (hit && !late) out.set(m, hit);
      };
      const worker = async () => { while (next < todo.length && !late) await one(todo[next++]); };
      // Au plus 8 secondes : ce qui n'est pas prêt garde le nom et l'affiche de l'add-on
      await Promise.race([Promise.all(Array.from({ length: 8 }, worker)), new Promise((r) => setTimeout(r, 8000))]);
      late = true;
    }
    const seen = seenTitles();
    return list.map((m) => {
      const o = out.get(m); if (!o) return all || featuredCard(m) ? m : null;
      if (!all && (adultTitle(o) || (!xmasTime() && xmasTitle(o)))) return null;
      const name = o.title || o.name || "", foreign = untranslated(o), own = plain(m.name) !== plain(name) && plain(m.name) !== plain(o.original_title || o.original_name);
      // Pas de titre français sur TMDB : on garde celui de l'add-on s'il en a un à lui, sinon la carte n'est pas mise en avant
      if (foreign && !own) return all ? m : null;
      return { ...m, name: foreign || !name ? m.name : name, poster: timg(o.poster_path, "w342") || m.poster, background: m.background || timg(o.backdrop_path, "w780"),
        releaseInfo: m.releaseInfo || String(o.release_date || o.first_air_date || "").slice(0, 4) || null };
    }).filter((m) => m && (all || (!seen.has(m) && (seen.add(m), true))));
  }
  /** Affiche cassée ou absente dans une carte : on la cherche sur TMDB (une seule fois), sinon le titre reste affiché. */
  window.tvoImgFb = async (img) => {
    const b = img.closest("[data-open]"); const n = b && b.getAttribute("aria-label"); const t = b && (b.dataset.open || "").split("|")[0];
    if (img.dataset.fb || !n || !/^(movie|series)$/.test(t || "")) { img.remove(); return; }
    img.dataset.fb = "1"; const f = await tmdbFind(t, n, null);
    if (f && f.poster && img.isConnected) img.src = f.poster; else img.remove();
  };
  async function tmdbEnrich(type, imdb, tmdbId, base) {
    try {
      const k = tkind(type);
      let tid = tmdbId;
      if (!tid && imdb) {
        const f = await tget(`/find/${imdb}`, { external_source: "imdb_id" });
        const r = (k === "tv" ? f.tv_results : f.movie_results) || [];
        tid = r[0] && r[0].id;
      }
      if (!tid) return base;
      const faEarly = k === "movie" ? fanartGet(type, imdb || String(tid)) : null;
      const d = await tget(`/${k}/${tid}`, { append_to_response: "credits,images,external_ids," + (k === "tv" ? "content_ratings" : "release_dates"), include_image_language: "fr,en,null" });
      const faP = faEarly || fanartGet(type, imdb || String(tid), d.external_ids && d.external_ids.tvdb_id);
      const logos = (d.images && d.images.logos) || [];
      const logo = (logos.find((l) => l.iso_639_1 === "fr") || logos.find((l) => l.iso_639_1 === "en") || {}).file_path;
      const b = base || {};
      const date = d.release_date || d.first_air_date || "";
      const m = {
        id: imdb || b.id || `tmdb:${type}:${tid}`, type, name: d.title || d.name || b.name || "",
        poster: timg(d.poster_path, "w500") || b.poster || null, background: timg((((d.images && d.images.backdrops) || []).find((x) => !x.iso_639_1) || {}).file_path || d.backdrop_path, "w1280") || b.background || null,
        logo: timg(logo, "w500") || b.logo || null, description: d.overview || null,
        released: b.released || date || null, releaseInfo: b.releaseInfo || date.slice(0, 4) || null, imdbRating: b.imdbRating || rating(d.vote_average),
        genres: (d.genres || []).map((g) => g.name).filter(Boolean).length ? d.genres.map((g) => g.name) : (b.genres || []),
        runtime: d.runtime ? d.runtime + " min" : (d.episode_run_time && d.episode_run_time[0] ? d.episode_run_time[0] + " min" : b.runtime || null),
        cast: ((d.credits && d.credits.cast) || []).slice(0, 6).map((c) => c.name).filter(Boolean),
        people: ((d.credits && d.credits.cast) || []).slice(0, 15).map((c) => ({ id: String(c.id), name: c.name, photo: timg(c.profile_path, "w185"), role: c.character || null })),
        director: b.director || [], defaultVideoId: b.defaultVideoId || null, videos: b.videos || [],
      };
      if (!m.cast.length) m.cast = b.cast || [];
      // Fanart.tv : logo HD en priorité, affiche et fond en secours s'il en manque
      const fa = await faP; if (fa) { if (fa.logo) m.logo = fa.logo; m.poster = m.poster || fa.poster || null; m.background = m.background || fa.background || null; }
      // Fiche complète : réalisateur, âge, statut, pays, langue, date, note TMDB, saga
      const dir = ((d.credits && d.credits.crew) || []).find((c) => c.job === "Director");
      if (dir) { m.people = [{ id: String(dir.id), name: dir.name, photo: timg(dir.profile_path, "w185"), role: dir.gender === 1 ? "Réalisatrice" : "Réalisateur", dir: true }, ...m.people]; if (!m.director.length) m.director = [dir.name]; }
      if (k === "tv" && !dir && (d.created_by || []).length) m.people = [...d.created_by.map((c) => ({ id: String(c.id), name: c.name, photo: timg(c.profile_path, "w185"), role: c.gender === 1 ? "Créatrice" : "Créateur", dir: true })), ...m.people];
      const cert = k === "tv" ? (((d.content_ratings || {}).results || []).find((r) => r.iso_3166_1 === "FR") || {}).rating
        : ((((d.release_dates || {}).results || []).find((r) => r.iso_3166_1 === "FR") || {}).release_dates || []).map((x) => x.certification).find(Boolean);
      const MO = ["janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre"];
      const dp = date.split("-").map(Number);
      m.extra = {
        cert: cert ? (cert === "U" || cert === "TP" ? "TP" : cert) : null,
        status: { Released: "SORTI", "Returning Series": "EN COURS", Ended: "TERMINÉE", Canceled: "ANNULÉE", Planned: "À VENIR", "In Production": "À VENIR", "Post Production": "À VENIR" }[d.status] || null,
        country: ((d.production_countries || [])[0] || {}).name || null, lang: d.original_language ? d.original_language.toUpperCase() : null,
        date: dp.length === 3 && dp[0] ? `${dp[2]} ${MO[dp[1] - 1]} ${dp[0]}` : null,
        tmdb: d.vote_average > 0 ? Math.round(d.vote_average * 10) : null,
      };
      if (d.belongs_to_collection) m.collectionId = String(d.belongs_to_collection.id);
      // Fiche complète façon Nuvio : scénaristes, sociétés de production (logos), pays et langue en toutes lettres
      const crewAll = (d.credits && d.credits.crew) || [];
      m.writers = [...new Set(crewAll.filter((c) => /^(Screenplay|Writer|Story|Novel|Author|Teleplay|Characters)$/.test(c.job)).map((c) => c.name))].slice(0, 3);
      const makers = (l, kind) => [...new Map((l || []).filter((c) => c.id && c.name).map((c) => [c.id, c])).values()].sort((a, b) => !a.logo_path - !b.logo_path)
        .map((c) => ({ key: `${kind}_${c.id}`, name: c.name, logo: c.logo_path ? timg(c.logo_path, "w300") : "" }));
      m.companies = [...(k === "tv" ? makers(d.networks, "net").slice(0, 3) : []), ...makers(d.production_companies, "comp").slice(0, 8)]; // studios, et chaînes pour une série
      const dn = (t, c) => { try { const v = new Intl.DisplayNames(["fr"], { type: t }).of(c); return v ? v.charAt(0).toUpperCase() + v.slice(1) : c; } catch (e) { return c; } };
      const iso = ((d.production_countries || [])[0] || {}).iso_3166_1 || (d.origin_country || [])[0];
      m.extra.countryName = iso ? dn("region", iso) : m.extra.country;
      m.extra.langName = d.original_language ? dn("language", d.original_language) : null;
      if (d.original_language === "fr") { FR_ORIG.add(String(m.id)); if (imdb) FR_ORIG.add(String(imdb)); FR_ORIG.add(`tmdb:${type}:${tid}`); }
      m.extra.statusFr = { Released: "Sorti", "Returning Series": "En cours", Ended: "Terminée", Canceled: "Annulée", Planned: "À venir", "In Production": "En production", "Post Production": "En post-production", Rumored: "Annoncé" }[d.status] || d.status || null;
      if (k === "tv") { m.extra.seasons = d.number_of_seasons || null; m.extra.episodes = d.number_of_episodes || null; }
      if (k === "tv") {
        const seasons = (d.seasons || []).map((x) => x.season_number).filter((n) => n > 0);
        const eps = (await Promise.all(seasons.map((n) => tget(`/tv/${tid}/season/${n}`).catch(() => null)))).filter(Boolean).flatMap((x) => x.episodes || []);
        const by = Object.fromEntries(eps.map((e) => [`${e.season_number}:${e.episode_number}`, e]));
        if (!m.videos.length && imdb) m.videos = eps.map((e) => ({ id: `${imdb}:${e.season_number}:${e.episode_number}`, title: "", season: e.season_number, episode: e.episode_number, released: e.air_date || null, thumbnail: null, overview: null }));
        m.videos = m.videos.map((v) => {
          const e = by[`${v.season}:${v.episode}`]; if (!e) return v;
          const name = e.name && !/^[ÉE]pisode \d+$/.test(e.name) ? e.name : null;
          return { ...v, title: name || "Épisode " + (v.episode ?? ""), overview: e.overview || null, thumbnail: timg(e.still_path, "w300") || v.thumbnail, released: v.released || e.air_date || null };
        });
      }
      m.tmdbId = String(tid); m.tmdbKind = k;
      m.episodes = m.videos.filter((v) => v.season != null).sort((x, y) => ((x.season || 1e9) - (y.season || 1e9)) || ((x.episode || 0) - (y.episode || 0)));
      return m;
    } catch { return base; }
  }


  // ------------------------------------------------------------------ chaînes TV gratuites (Free-TV/IPTV, légal)
  const FREETV = { URL: "freetv://fr", PLAYLIST: "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlists/playlist_france.m3u8", list: null };
  FREETV.addon = { url: FREETV.URL, manifest: { id: "tvo.freetv.fr", name: "Chaînes TV gratuites (France)", version: "1",
    description: "Chaînes gratuites et légales en direct (liste Free-TV/IPTV).", types: ["tv"], idPrefixes: ["freetv:"],
    resources: [{ name: "catalog" }, { name: "meta" }, { name: "stream" }],
    catalogs: [] } };
  FREETV.CATS = [["gen", "Chaînes généralistes"], ["info", "Chaînes d'info"], ["sport", "Sport"], ["kids", "Jeunesse"], ["local", "Chaînes régionales et locales"], ["other", "Autres chaînes"]];
  FREETV.addon.manifest.catalogs = [...FREETV.CATS.map(([id, name]) => ({ type: "tv", id, name, extra: [], extraRequired: [], extraSupported: [] })),
    { type: "tv", id: "search", name: "Chaînes TV", extra: [{ name: "search", isRequired: true, options: [] }], extraRequired: [], extraSupported: [] }];
  function chanCategory(name) {
    const n = name.toLowerCase().replace(/^\d+\s*[-.:]?\s*/, "");
    if (/info|news|24|bfm|lci|cnews|lcp|sénat|senat|cgtn|euronews|africanews|inter/.test(n)) return "info";
    if (/sport|équipe|equipe/.test(n)) return "sport";
    if (/gulli|kids|junior|toon|enfant/.test(n)) return "kids";
    if (/^(tf1|france [2-5]|m6|arte|tmc|tfx|w9|6ter|cstar|c8|nrj|rmc|tv5|chérie|cherie)/.test(n)) return "gen";
    if (/tv |alsace|mulhouse|bretagne|provence|lyon|paris|azur|normandie|corse|antilles|réunion|reunion/.test(n)) return "local";
    return "other";
  }
  async function freeChannels() {
    if (FREETV.list) return FREETV.list;
    const txt = await (await fetch(FREETV.PLAYLIST)).text();
    const out = []; let info = null; const seen = new Set();
    txt.split(/\r?\n/).forEach((l) => {
      l = l.trim();
      if (l.startsWith("#EXTINF")) info = l;
      else if (l && !l.startsWith("#") && info) {
        const name = info.slice(info.lastIndexOf(",") + 1).replace(/[ⒼⓎⒹⓉⓈ]/g, "").trim();
        const logo = (info.match(/tvg-logo="([^"]*)"/) || [])[1] || null;
        const id = "freetv:" + name.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
        const chno = parseInt((info.match(/tvg-chno="(\d+)"/) || [])[1], 10) || 999;
        if (!seen.has(id)) { seen.add(id); out.push({ id, name, logo, url: l, chno, cat: chanCategory(name) }); }
        info = null;
      }
    });
    return (FREETV.list = out.sort((a, b) => a.chno - b.chno || a.name.localeCompare(b.name)));
  }
  const freePreview = (c) => ({ id: c.id, type: "tv", name: c.name, poster: c.logo, background: null, logo: c.logo, description: "Chaîne en direct, gratuite.", releaseInfo: c.chno < 999 ? "Canal " + c.chno : null, imdbRating: null, genres: ["En direct"] });
  async function freeCatalog(catId, extra) {
    if (Number(extra.skip) > 0) return [];
    const q = (extra.search || "").toLowerCase();
    return (await freeChannels()).filter((c) => (q ? c.name.toLowerCase().includes(q) : catId === "fr" || c.cat === catId)).map(freePreview);
  }
  async function freeMeta(id) {
    const c = (await freeChannels()).find((x) => x.id === id); if (!c) return null;
    return { ...freePreview(c), runtime: null, videos: [], cast: [], director: [], defaultVideoId: null, episodes: [] };
  }
  async function freeStreams(id) {
    const c = (await freeChannels()).find((x) => x.id === id); if (!c) return [];
    const direct = /\.(m3u8|mp4|mpd)(\?|$)/i.test(c.url);
    return [{ addonName: FREETV.addon.manifest.name, name: c.name, title: direct ? "Direct" : "S'ouvre dans l'appli ou le site de la chaîne",
      url: direct ? c.url : null, externalUrl: direct ? null : c.url, infoHash: null, headers: {}, needsHeaders: false, subtitles: [], bingeGroup: null, quality: 0 }];
  }
  // Suggestions : [adresse, nom, description, groupe, étiquettes]
  /** TVO refuse les chaînes TV : listes M3U, chaînes gratuites et add-ons qui ne fournissent que de la télé en direct. */
  const NO_TV = "Les chaînes TV ne sont pas prises en charge par TVO";
  const TVT = (t) => t === "tv" || t === "channel";
  function isTvAddon(a) {
    if (!a || !a.manifest) return false;
    if (a.url === FREETV.URL || String(a.url).startsWith(M3U.P) || /^tvo\.(m3u|freetv)/.test(a.manifest.id || "")) return true;
    const types = [...(a.manifest.types || []), ...(a.manifest.resources || []).flatMap((r) => r.types || [])];
    return types.length > 0 && types.every(TVT);
  }
  function stripTv(a) {
    const m = a.manifest;
    return { ...a, manifest: { ...m, types: (m.types || []).filter((t) => !TVT(t)), catalogs: (m.catalogs || []).filter((c) => !TVT(c.type)),
      resources: (m.resources || []).map((r) => (r.types ? { ...r, types: r.types.filter((t) => !TVT(t)) } : r)) } };
  }
  const cleanAddons = (l) => (l || []).filter((a) => !isTvAddon(a)).map(stripTv);
  const SUGGESTIONS = [
    ["https://opensubtitles-v3.strem.io/manifest.json", "OpenSubtitles", "Sous-titres français et toutes langues, ajoutés automatiquement au lecteur.", "Sous-titres", "Recommandé"],
    ["https://7a82163c306e-stremio-netflix-catalog-addon.baby-beamup.club/manifest.json", "Streaming Catalogs", "Rangées « Sur Netflix », « Sur Prime Video », « Sur Disney+ »…", "Catalogues", "Configurable"],
    ["https://amtvod.fr/addon/manifest.json", "amtVOD", "Radar des sorties : disponible en VOD, dates confirmées, au cinéma (VF, VOSTFR).", "Catalogues", "Sorties"],
    ["https://anime-kitsu.strem.fun/manifest.json", "Anime Kitsu", "Catalogues et fiches d'animés (saisons, épisodes).", "Catalogues", "Animés"],
    ["https://94c8cb9f702d-tmdb-addon.baby-beamup.club/manifest.json", "TMDB Addon", "Catalogues TMDB supplémentaires. Facultatif : TVO intègre déjà TMDB en français.", "Catalogues", "Facultatif"],
    ["https://watchhub.strem.io/manifest.json", "WatchHub", "Sur chaque fiche, les plateformes officielles où regarder le titre.", "Où regarder", "Liens officiels"],
    ["https://v3-channels.strem.io/manifest.json", "YouTube", "Tes chaînes YouTube préférées dans TVO.", "Vidéos", ""],
  ];
  const SUG_GROUPS = [["Sous-titres", "Afficher des sous-titres pendant la lecture"],
    ["Catalogues", "Ajouter des rangées de films et séries à l'accueil"], ["Où regarder", "Retrouver un titre sur les plateformes officielles"], ["Vidéos", "Autres contenus vidéo"]];
  const CATEGORIES = ["Catalogues", "Streaming", "Chaînes TV", "Sous-titres", "Autres"];
  function addonCategory(a) {
    const m = a.manifest, res = m.resources.map((r) => r.name);
    if ((m.types || []).some((t) => t === "tv" || t === "channel") || m.catalogs.some((c) => c.type === "tv" || c.type === "channel")) return "Chaînes TV";
    if (res.includes("stream")) return "Streaming";
    if (res.includes("catalog") || res.includes("meta")) return "Catalogues";
    if (res.includes("subtitles")) return "Sous-titres";
    return "Autres";
  }


  // ------------------------------------------------------------------ listes M3U de l'utilisateur (chaînes + logos)
  const M3U = { P: "m3u:", lists: new Map() };
  const isM3u = (s) => String(s).startsWith(M3U.P) || /\.m3u8?(\?|$)|get\.php|type=m3u/i.test(String(s).trim());
  const m3uHash = (u) => { let h = 0; for (const ch of u) h = (h * 31 + ch.charCodeAt(0)) | 0; return (h >>> 0).toString(16); };
  const slugify = (s) => s.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
  function parseM3u(txt, h) {
    const out = []; let info = null; let hdr = {}; const seen = new Set();
    txt.split(/\r?\n/).forEach((l) => {
      l = l.trim();
      if (l.startsWith("#EXTINF")) { info = l; hdr = {}; }
      else if (l.startsWith("#EXTVLCOPT:http-user-agent=")) hdr["User-Agent"] = l.split("=").slice(1).join("=");
      else if (l.startsWith("#EXTVLCOPT:http-referrer=")) hdr.Referer = l.split("=").slice(1).join("=");
      else if (l && !l.startsWith("#") && info) {
        const attr = (n) => ((info.match(new RegExp(n + '="([^"]*)"')) || [])[1] || "").trim() || null;
        const raw = (info.slice(info.lastIndexOf(",") + 1).replace(/[ⒼⓎⒹⓉⓈ]/g, "").trim()) || attr("tvg-name") || "Chaîne";
        const num = parseInt(attr("tvg-chno"), 10) || parseInt((raw.match(/^(\d+)\s*[-.:]/) || [])[1], 10) || 9999;
        const name = raw.replace(/^\d+\s*[-.:]\s*/, "").replace(/\s*\((\d{3,4}p|\d+p)\)|\s*\[(geo-blocked|not 24\/7)\]/gi, "").trim() || raw;
        const id = `${M3U.P}${h}:${slugify(name)}`;
        if (attr("http-user-agent") && !hdr["User-Agent"]) hdr["User-Agent"] = attr("http-user-agent");
        if (attr("http-referrer") && !hdr.Referer) hdr.Referer = attr("http-referrer");
        if (!seen.has(id)) { seen.add(id); out.push({ id, name, logo: attr("tvg-logo"), tvgId: (attr("tvg-id") || "").replace(/@.*$/, ""), chno: num, url: l, group: attr("group-title") || "", headers: { ...hdr } }); }
        info = null;
      }
    });
    return out;
  }
  async function m3uChannels(addonUrl) {
    if (M3U.lists.has(addonUrl)) return M3U.lists.get(addonUrl);
    const url = addonUrl.slice(M3U.P.length);
    const txt = await (await fetch(url)).text();
    const list = parseM3u(txt, m3uHash(url)); M3U.lists.set(addonUrl, list); return list;
  }
  /** Logo automatique (dépôt public tv-logo/tv-logos) quand la liste n'en fournit pas. */
  function guessLogo(name) {
    const b = String(name || "").normalize("NFD").replace(/\p{M}+/gu, "").toLowerCase()
      .replace(/\b(fhd|uhd|hd|sd|4k|hevc|h265)\b|\(.*?\)|\[.*?\]/g, " ").replace(/\+/g, " plus ").replace(/&/g, " and ")
      .replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "");
    return b ? `https://raw.githubusercontent.com/tv-logo/tv-logos/main/countries/france/${b}-fr.png` : null;
  }
  function logoCandidates(name, given) {
    const b = String(name || "").normalize("NFD").replace(/\p{M}+/gu, "").toLowerCase()
      .replace(/\b(fhd|uhd|hd|sd|4k|hevc|h265|backup|direct)\b|\(.*?\)|\[.*?\]|\|.*$/g, " ").replace(/\+/g, " plus ").replace(/&/g, " and ")
      .replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "");
    const R = "https://raw.githubusercontent.com/tv-logo/tv-logos/main/countries/";
    const out = [given];
    if (b) out.push(`${R}france/${b}-fr.png`, `${R}france/${b.replace(/-/g, "")}-fr.png`, `${R}belgium/${b}-be.png`, `${R}switzerland/${b}-ch.png`,
      `${R}united-kingdom/${b}-uk.png`, `${R}united-states/${b}-us.png`, `${R}international/${b}-int.png`);
    return [...new Set(out.filter(Boolean))];
  }
  /** Cherche le logo officiel de chaque chaîne (une seule fois, mémorisé). */
  const LOGO_CACHE = LS.get("logos", {});
  const chanKey = (name) => slugify(String(name || ""));
  const loadsImage = (url) => new Promise((ok) => { const i = new Image(); const t = setTimeout(() => ok(false), 6000);
    i.onload = () => { clearTimeout(t); ok(i.naturalWidth > 8); }; i.onerror = () => { clearTimeout(t); ok(false); }; i.src = url; });
  async function resolveLogos(list, onFound) {
    const todo = list.filter((c) => !(chanKey(c.name) in LOGO_CACHE)).slice(0, 600);
    let i = 0;
    const worker = async () => {
      while (i < todo.length) {
        const c = todo[i++]; let found = null;
        for (const u of logoCandidates(c.name, c.logo)) { if (await loadsImage(u)) { found = u; break; } }
        LOGO_CACHE[chanKey(c.name)] = found || "";
        if (found && onFound) onFound(c, found);
      }
    };
    await Promise.all(Array.from({ length: 6 }, worker));
    LS.set("logos", LOGO_CACHE);
  }
  const bestLogo = (c) => LOGO_CACHE[chanKey(c.name)] || c.logo || null;

  // ------------------------------------------------------------------ programmes TV en direct (guide XMLTV, comme Molotov / Freebox)
  const EPG_URL = "https://xmltvfr.fr/xmltv/xmltv_tnt.xml";
  const EPG = { ids: {}, names: {}, t: 0, loading: null };
  (() => { const c = LS.get("epg", null); if (c && Date.now() - c.t < 6 * 3600e3) Object.assign(EPG, c); })();
  const normChan = (n) => String(n || "").normalize("NFD").replace(/\p{M}+/gu, "").toLowerCase()
    .replace(/\((\d+p)\)|\b(hd|fhd|uhd|sd|4k|tv|tnt|channel|chaine)\b/g, "").replace(/\+/g, "plus").replace(/&/g, "and").replace(/[^a-z0-9]/g, "");
  const xmlTime = (v) => { const m = String(v).match(/^(\d{4})(\d\d)(\d\d)(\d\d)(\d\d)(\d\d)\s*([+-]\d{4})?/); if (!m) return 0;
    const tz = m[7] ? (m[7][0] === "-" ? -1 : 1) * (Number(m[7].slice(1, 3)) * 60 + Number(m[7].slice(3))) : 0;
    return Date.UTC(+m[1], +m[2] - 1, +m[3], +m[4], +m[5], +m[6]) - tz * 60000; };
  const unxml = (t) => String(t || "").replace(/<!\[CDATA\[|\]\]>/g, "").replace(/&amp;/g, "&").replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&quot;/g, '"').replace(/&apos;|&#39;/g, "'").trim();
  function loadEpg(force) {
    if (!force && EPG.t && Date.now() - EPG.t < 3 * 3600e3) return Promise.resolve(EPG);
    if (EPG.loading) return EPG.loading;
    EPG.loading = (async () => {
      try {
        const txt = await (await fetch(EPG_URL)).text();
        const ids = {}, names = {}; const now = Date.now(), from = now - 2 * 3600e3, to = now + 18 * 3600e3;
        for (const m of txt.matchAll(/<channel id="([^"]+)">([\s\S]*?)<\/channel>/g)) {
          const id = m[1]; ids[id] = [];
          for (const d of m[2].matchAll(/<display-name[^>]*>([\s\S]*?)<\/display-name>/g)) names[normChan(unxml(d[1]))] = id;
          names[normChan(id.replace(/\.[a-z]{2}$/i, ""))] = id;
        }
        for (const m of txt.matchAll(/<programme start="([^"]+)" stop="([^"]+)" channel="([^"]+)"[^>]*>([\s\S]*?)<\/programme>/g)) {
          const a = xmlTime(m[1]), b = xmlTime(m[2]); if (b < from || a > to || !ids[m[3]]) continue;
          const body = m[4], g = (re) => unxml((body.match(re) || [])[1]);
          ids[m[3]].push({ a, b, t: g(/<title[^>]*>([\s\S]*?)<\/title>/), s: g(/<sub-title[^>]*>([\s\S]*?)<\/sub-title>/).slice(0, 80),
            c: g(/<category[^>]*>([\s\S]*?)<\/category>/), i: (body.match(/<icon src="([^"]+)"/) || [])[1] || "", d: g(/<desc[^>]*>([\s\S]*?)<\/desc>/).slice(0, 260) });
        }
        Object.values(ids).forEach((l) => l.sort((x, y) => x.a - y.a));
        Object.assign(EPG, { ids, names, t: Date.now() });
        LS.set("epg", { ids, names, t: EPG.t });
      } catch { /* pas de guide : les chaînes restent lisibles */ }
      EPG.loading = null; return EPG;
    })();
    return EPG.loading;
  }
  function epgFor(ch) {
    const tid = ch.tvgId && Object.keys(EPG.ids).find((k) => k.toLowerCase() === String(ch.tvgId).toLowerCase());
    const id = tid || EPG.names[normChan(ch.name)];
    return id ? EPG.ids[id] || [] : [];
  }
  function nowNext(ch) {
    const l = epgFor(ch), n = Date.now(); const i = l.findIndex((p) => p.a <= n && p.b > n);
    if (i < 0) return null;
    return { now: l[i], next: l[i + 1] || null, pct: Math.round(((n - l[i].a) / (l[i].b - l[i].a)) * 100), list: l.slice(i, i + 8) };
  }
  const hm = (t) => new Date(t).toLocaleTimeString("fr-FR", { hour: "2-digit", minute: "2-digit" });

  // Suggestions de chaînes gratuites et légales (listes publiques sur GitHub : iptv-org, Free-TV)
  const LIVE_SUGG = [
    ["https://raw.githubusercontent.com/Free-TV/IPTV/master/playlists/playlist_france.m3u8", "TNT gratuite", "Les chaînes françaises en accès libre : France TV, Arte, LCP, franceinfo…", "🇫🇷", "#2f5bff", "#e11d48"],
    ["https://iptv-org.github.io/iptv/countries/fr.m3u", "France · toutes les chaînes libres", "Chaînes nationales, régionales et thématiques diffusées gratuitement", "📺", "#1d4ed8", "#0ea5e9"],
    ["https://iptv-org.github.io/iptv/categories/news.m3u", "Info du monde", "Chaînes d'information en continu du monde entier", "🌍", "#0f766e", "#22c55e"],
    ["https://iptv-org.github.io/iptv/categories/kids.m3u", "Enfants", "Dessins animés et programmes jeunesse en direct", "🧸", "#f59e0b", "#ec4899"],
    ["https://iptv-org.github.io/iptv/categories/music.m3u", "Musique", "Clips et concerts en continu", "🎵", "#7c3aed", "#db2777"],
    ["https://iptv-org.github.io/iptv/countries/be.m3u", "Belgique", "RTBF, chaînes belges en accès libre", "🇧🇪", "#111827", "#eab308"],
    ["https://iptv-org.github.io/iptv/countries/ch.m3u", "Suisse", "RTS et chaînes suisses en accès libre", "🇨🇭", "#dc2626", "#7f1d1d"],
    ["http://mafreebox.freebox.fr/freeboxtv/playlist.m3u", "Freebox TV", "Abonnés Free : toutes tes chaînes, depuis le Wi-Fi de ta Freebox", "📡", "#991b1b", "#111827"],
  ];
  const liveInstalled = (u) => S.addons.some((a) => a.url === M3U.P + u);
  function liveSuggHTML() {
    return `<div class="lsugg">${LIVE_SUGG.map(([u, n, d, ic, c1, c2]) => `<div class="lscard" style="--c1:${c1};--c2:${c2}">
      <span class="lsic">${ic}</span><b>${esc(n)}</b><span class="small">${esc(d)}</span>
      <button class="btn sm ${liveInstalled(u) ? "" : "primary"}" data-live="${esc(u)}" data-name="${esc(n)}" ${liveInstalled(u) ? "disabled" : ""}>${liveInstalled(u) ? "✓ Ajoutée" : "+ Ajouter"}</button></div>`).join("")}</div>`;
  }
  async function addLive(u, n) {
    toast("Ajout de « " + n + " »…");
    try { const a = await installM3u(u, n); const i = S.addons.findIndex((x) => x.url === a.url); if (i >= 0) S.addons[i] = a; else S.addons.push(a); saveAddons(); cache.clear(); toast("Chaînes ajoutées ✓"); screenLive(); }
    catch (e) { toast(e.message || "Liste injoignable", 4000); }
  }
  const m3uUsesGroups = (list) => new Set(list.map((c) => c.group).filter(Boolean)).size > 1;
  const m3uCat = (c, g) => (g ? c.group || "Autres" : chanCategory(c.name));
  async function installM3u(input, name) {
    const url = String(input).trim().replace(/^m3u:/, ""); const addonUrl = M3U.P + url;
    M3U.lists.delete(addonUrl);
    setTimeout(() => m3uChannels(addonUrl).then((l) => resolveLogos(l)).catch(() => {}), 1500);
    let list;
    try { list = await m3uChannels(addonUrl); } catch (e) { throw new Error(/mafreebox/.test(url) ? "Freebox introuvable : connecte-toi au Wi-Fi de ta Freebox" : e.message); }
    if (!list.length) throw new Error("liste vide ou illisible");
    const g = m3uUsesGroups(list);
    const cats = g ? [...new Set(list.map((c) => c.group || "Autres"))].slice(0, 40).map((x) => [x, x]) : FREETV.CATS.filter(([id]) => list.some((c) => chanCategory(c.name) === id));
    return { url: addonUrl, manifest: { id: "tvo.m3u." + m3uHash(url), name: name || (/mafreebox/.test(url) ? `Freebox TV (${list.length} chaînes)` : `Ma liste M3U (${list.length} chaînes)`), version: "1", description: url,
      types: ["tv"], idPrefixes: [`${M3U.P}${m3uHash(url)}:`], resources: [{ name: "catalog" }, { name: "meta" }, { name: "stream" }],
      catalogs: [...cats.map(([id, n]) => ({ type: "tv", id, name: n, extra: [], extraRequired: [], extraSupported: [] })),
        { type: "tv", id: "search", name: "Chaînes M3U", extra: [{ name: "search", isRequired: true, options: [] }], extraRequired: [], extraSupported: [] }] } };
  }
  const m3uPreview = (c) => ({ id: c.id, type: "tv", name: c.name, tvgId: c.tvgId || "", poster: bestLogo(c), background: null, logo: bestLogo(c),
    description: "Chaîne en direct" + (c.group ? " · " + c.group : ""), releaseInfo: c.chno < 9999 ? "Canal " + c.chno : null, imdbRating: null, genres: ["En direct"] });
  async function m3uCatalog(a, catId, extra) {
    if (Number(extra.skip) > 0) return [];
    const list = await m3uChannels(a.url); const g = m3uUsesGroups(list); const q = (extra.search || "").toLowerCase();
    return list.filter((c) => (q ? c.name.toLowerCase().includes(q) : m3uCat(c, g) === catId)).sort((x, y) => x.chno - y.chno || x.name.localeCompare(y.name)).map(m3uPreview);
  }
  const m3uAddonFor = (id) => S.addons.find((a) => a.url.startsWith(M3U.P) && id.startsWith(`${M3U.P}${m3uHash(a.url.slice(M3U.P.length))}:`));
  async function m3uMeta(id) {
    const a = m3uAddonFor(id); if (!a) return null;
    const c = (await m3uChannels(a.url)).find((x) => x.id === id); if (!c) return null;
    return { ...m3uPreview(c), runtime: null, videos: [], cast: [], director: [], people: [], defaultVideoId: null, episodes: [] };
  }
  async function m3uStreams(id) {
    const a = m3uAddonFor(id); if (!a) return [];
    const c = (await m3uChannels(a.url)).find((x) => x.id === id); if (!c) return [];
    const web = /youtube\.com|youtu\.be|dailymotion|twitch\.tv/i.test(c.url);
    const rtsp = /^rtsp:/i.test(c.url);
    return [{ addonName: a.manifest.name, name: c.name, title: web ? "S'ouvre dans l'appli de la chaîne" : rtsp ? "S'ouvre dans VLC" : "Direct", url: web || rtsp ? null : c.url,
      externalUrl: web ? c.url : rtsp ? (isIOS ? "vlc-x-callback://x-callback-url/stream?url=" + enc(c.url) : "vlc://" + c.url) : null,
      infoHash: null, headers: c.headers, needsHeaders: Object.keys(c.headers).length > 0, subtitles: [], bingeGroup: null, quality: 0 }];
  }

  function normalize(input) {
    let u = String(input || "").trim();
    if (u.startsWith("stremio://")) u = "https://" + u.slice(10);
    if (!/^https?:\/\//.test(u)) u = "https://" + u;
    return u.split("/manifest.json")[0].replace(/\/+$/, "");
  }

  function parseManifest(o) {
    const arr = (v) => (Array.isArray(v) ? v : v ? [v] : []);
    return {
      id: o.id || "addon", name: o.name || "Add-on", version: o.version || "", description: o.description || "", logo: o.logo || null,
      types: arr(o.types),
      resources: arr(o.resources).map((r) => (typeof r === "string" ? { name: r } : r && r.name ? { name: r.name, types: r.types, idPrefixes: r.idPrefixes } : null)).filter(Boolean),
      catalogs: arr(o.catalogs).filter((c) => c && c.type && c.id).map((c) => ({
        type: c.type, id: c.id, name: c.name || c.id,
        extra: arr(c.extra).filter((e) => e && e.name).map((e) => ({ name: e.name, isRequired: !!e.isRequired, options: arr(e.options) })),
        extraRequired: arr(c.extraRequired), extraSupported: arr(c.extraSupported),
      })),
      idPrefixes: o.idPrefixes && o.idPrefixes.length ? o.idPrefixes : null,
      configurable: !!(o.behaviorHints && (o.behaviorHints.configurable || o.behaviorHints.configurationRequired)),
    };
  }
  async function installAddon(input) {
    if (String(input).startsWith(FREETV.URL) || isM3u(input)) throw new Error(NO_TV);
    const base = normalize(input);
    const a = { url: base, manifest: parseManifest(await getJson(base + "/manifest.json")) };
    if (isTvAddon(a)) throw new Error(NO_TV);
    return stripTv(a);
  }
  const catRequires = (c) => c.extra.some((e) => e.isRequired) || (c.extraRequired || []).length > 0;
  const catSupports = (c, n) => c.extra.some((e) => e.name === n) || (c.extraSupported || []).includes(n);
  const catOnlyRequires = (c, n) => [...c.extra.filter((e) => e.isRequired).map((e) => e.name), ...(c.extraRequired || [])].every((x) => x === n);
  const catOptions = (c, n) => (c.extra.find((e) => e.name === n) || {}).options || [];

  function supports(a, resource, type, id) {
    const m = a.manifest;
    const r = m.resources.find((x) => x.name === resource);
    if (!r) return false;
    const types = r.types || m.types;
    if (types && types.length && !types.includes(type)) return false;
    const pre = r.idPrefixes || m.idPrefixes;
    if (id && pre && pre.length && !pre.some((p) => id.startsWith(p))) return false;
    return true;
  }

  function preview(o, type) {
    const id = o.id || o.imdb_id; if (!id) return null;
    return {
      id, type: o.type || type, name: o.name || o.title || "", poster: o.poster || mhImg("poster", id), background: o.background || mhImg("background", id),
      logo: o.logo || null, description: o.description || null, releaseInfo: o.releaseInfo || (o.year ? String(o.year) : null),
      imdbRating: o.imdbRating || null, genres: o.genres || o.genre || [],
    };
  }
  /** Un catalogue, TMDB ou add-on. Profil Kids : seulement les titres pour les 0-8 ans, quel que soit l'add-on. */
  async function catalog(a, c, extra = {}) {
    if (a.url === TMDB.URL) return kidsNow() || String(c.id).startsWith("kids") || extra.kids === "1" ? kidsCatalog(c, extra) : rawCatalog(a, c, extra);
    const list = await rawCatalog(a, c, extra);
    return kidsNow() ? filterKids(list) : list;
  }
  async function rawCatalog(a, c, extra) {
    if (a.url === TMDB.URL) {
      // 50 titres par catalogue : 3 pages TMDB fusionnées, dédoublonnées
      const base = Number(extra.skip) || 0;
      const pages = await Promise.all([0, 20, 40].map((o) => tmdbCatalog(c, { ...extra, skip: base + o }).catch(() => null)));
      if (pages.every((x) => x === null)) throw new Error("catalogue injoignable"); // panne : à ne pas confondre avec un catalogue vide
      const seen = new Set();
      return pages.flat().filter((m) => m && !seen.has(m.id) && seen.add(m.id)).slice(0, 50);
    }
    if (a.url === FREETV.URL) return freeCatalog(c.id, extra);
    if (a.url.startsWith(M3U.P)) return m3uCatalog(a, c.id, extra);
    const keys = Object.keys(extra);
    const ex = keys.length ? "/" + keys.map((k) => `${k}=${enc(extra[k])}`).join("&") : "";
    const url = `${a.url}/catalog/${c.type}/${enc(c.id)}${ex}.json`;
    if (cache.has(url)) return cache.get(url);
    const d = await getJson(url);
    const seen = new Set();
    let list = (d.metas || []).map((m) => preview(m, c.type)).filter((m) => m && !seen.has(m.id) && seen.add(m.id))
      .map((m) => (a.manifest.id === "com.linvo.cinemeta" ? { ...m, description: null } : m)); // pas de résumés anglais
    // Catalogues d'add-ons (ex. French Stream) : nom et affiche de la fiche TMDB quand le titre est retrouvé sûrement
    list = await matchCards(list, /derni|nouve|récent|sortie|latest|new/i.test(c.name || ""), !!extra.search);
    list.forEach((m) => previewCache.set(m.id, m));
    cache.set(url, list);
    return list;
  }
  const previewCache = new Map(); // cartes des catalogues : fiche de secours quand l'add-on n'en fournit pas
  async function meta(type, id) {
    const k = type + "/" + id;
    if (metaCache.has(k)) return metaCache.get(k);
    if (id.startsWith("freetv:")) return freeMeta(id);
    if (id.startsWith(M3U.P)) return m3uMeta(id);
    const tmdbId = id.startsWith("tmdb:") ? id.split(":")[2] : null;
    const realId = tmdbId ? (await tmdbImdb(id)) || id : id;
    let m = metaCache.get(type + "/" + realId) || (realId.startsWith("tmdb:") ? null : await addonMeta(type, realId));
    if (tmdbOn()) {
      // Identifiant propre à l'add-on (ni IMDb ni TMDB) : le titre est retrouvé par son nom
      const own = m && !tmdbId && !realId.startsWith("tt") ? await tmdbFind(type, m.name, m.releaseInfo, false, !!m.poster) : null;
      m = await tmdbEnrich(type, realId.startsWith("tt") ? realId : null, tmdbId || (own && own.id), m);
    }
    // Add-on sans fiche (ex. French Stream) : fiche faite à partir de la carte du catalogue, complétée par TMDB retrouvé par le nom.
    // L'identifiant de l'add-on est gardé pour que ses sources fonctionnent.
    if (!m && previewCache.has(id)) {
      const p = previewCache.get(id);
      const base = { ...p, people: [], runtime: null, videos: [], cast: [], director: [], defaultVideoId: type === "movie" ? id : null };
      const f = await tmdbFind(type, p.name, p.releaseInfo, false, !!p.poster);
      m = f ? { ...(await tmdbEnrich(type, null, f.id, base) || base), id, defaultVideoId: base.defaultVideoId } : base;
    }
    if (m) m = await completeMeta(type, m);
    if (m) { metaCache.set(k, m); metaCache.set(type + "/" + m.id, m); }
    return m;
  }
  async function addonMeta(type, id) {
    for (const a of myAddons().filter((x) => supports(x, "meta", type, id))) {
      try {
        const d = await getJson(`${a.url}/meta/${type}/${enc(id)}.json`);
        const o = d && d.meta; if (!o) continue;
        const p = preview(o, type); if (!p) continue;
        const videos = (o.videos || []).filter((v) => v && v.id).map((v) => ({
          id: v.id, title: v.title || v.name || "", season: v.season ?? null, episode: v.episode ?? v.number ?? null,
          released: v.released || null, thumbnail: v.thumbnail || null, overview: v.overview || v.description || null,
        }));
        if (a.manifest.id === "com.linvo.cinemeta") { p.description = null; videos.forEach((v) => (v.overview = null)); }
        const m = { ...p, people: [], runtime: o.runtime || null, videos, cast: (o.cast || []).slice(0, 6), director: o.director || [],
          defaultVideoId: (o.behaviorHints && o.behaviorHints.defaultVideoId) || null };
        m.episodes = videos.filter((v) => v.season != null).sort((x, y) => ((x.season || 1e9) - (y.season || 1e9)) || ((x.episode || 0) - (y.episode || 0)));
        return m;
      } catch { /* next add-on */ }
    }
    return null;
  }
  // Même règle que sur la télé : le nom du fichier (« 1080p ») passe avant l'étiquette de l'add-on (« 4K »), un chiffre avant « UHD »
  const quality = (name, title) => {
    const lv = { 2160: 4, 1080: 3, 720: 2, 576: 1, 480: 1 }, exp = /(?<![0-9a-z])(2160|1080|720|576|480)\s?[pi](?![a-z0-9])/i;
    for (const t of [title || "", name || ""]) { const m = t.match(exp); if (m) return lv[m[1]]; }
    const all = `${title || ""} ${name || ""}`, bare = all.match(/(?<![0-9a-z])(2160|1080|720|576|480)(?![0-9a-z])(?!\s?(?:MB|Mo|GB|Go|ms|kb))/i);
    if (bare) return lv[bare[1]];
    return /(?<![0-9a-z])(4k(?:[ ._-]?light)?|uhd|ultra[ ._-]?hd|(?:3840|4096)\s?[x×]\s?\d{4})(?![0-9a-z])/i.test(all) ? 4 : /(?<![0-9a-z])(fhd|full\s?hd)(?![0-9a-z])/i.test(all) ? 3 : /(?<![0-9a-z])sd(?![0-9a-z])/i.test(all) ? 1 : 0;
  };
  const qLabel = (q) => ["Auto", "SD", "720p", "1080p", "4K"][q];
  // Qualité souhaitée (réglage) : all | 1080 | 720 ; synchronisée avec la télé (l'ancien « 4k » vaut « all »)
  const QPREFS = [["all", "Toutes"], ["1080", "1080p", "Full HD seulement"], ["720", "720p et moins", "Pour une connexion lente"]];
  const qpref = () => { const v = (LS.get("qpref", { v: "all", t: 0 }) || {}).v; return !v || v === "4k" ? "all" : v; };
  const qpass = (s) => { const p = qpref(); if (p === "all" || !s.quality) return true;
    return p === "1080" ? s.quality === 3 : s.quality <= 2; };
  // Sources signalées : masquées pour tout le monde (synchro) jusqu'à expiration (14 jours), le temps qu'elles soient mises à jour
  const BAD_TTL = 14 * 864e5;
  const srcKey = (u) => { let h = 5381; const x = String(u || "").split("?")[0]; for (let i = 0; i < x.length; i++) h = ((h << 5) + h + x.charCodeAt(i)) | 0; return (h >>> 0).toString(36); };
  const badMap = () => { const m = LS.get("badsrc", {}), now = Date.now(); let ch = false;
    Object.keys(m).forEach((k) => { if (now - m[k] > BAD_TTL) { delete m[k]; ch = true; } }); if (ch) LS.set("badsrc", m); return m; };
  const isBad = (s) => !!s.url && srcKey(s.url) in badMap();
  function reportSource(s) { const m = badMap(); m[srcKey(s.url)] = Date.now(); LS.set("badsrc", m); syncNow && syncNow(); }
  /** Certains add-ons renvoient un faux « résultat » pour dire qu'ils n'ont rien trouvé (« Aucun résultat pour ce titre… ») :
   *  ce n'est pas une source, on l'ignore (sinon il s'affiche comme une vraie source et bloque le message « Prochainement »). */
  const NO_RESULT = /(?:^|[\s\[(|:-])(?:aucun(?:e)?\s+(?:r[ée]sultat|source|stream|lien|fichier|torrent|flux)|pas de\s+(?:r[ée]sultat|source|stream|lien)|aucun(?:e)? r[ée]sultat|no\s+(?:results?|streams?|sources?|torrents?|links?)(?:\s+(?:found|available))?|nothing found|not found|introuvable)/i;
  const isNoResult = (name, title) => NO_RESULT.test(`${name || ""} ${title || ""}`.slice(0, 200));
  function parseStream(o, addonName) {
    const url = o.url || null;
    const ext = o.externalUrl || (o.ytId ? "https://www.youtube.com/watch?v=" + o.ytId : null);
    if (!url && !ext && !o.infoHash) return null;
    const hints = o.behaviorHints || {};
    const headers = (hints.proxyHeaders && hints.proxyHeaders.request) || {};
    const name = o.name || addonName;
    const title = o.title || o.description || "";
    if (isNoResult(name, title)) return null;
    return { addonName, name, title, url, externalUrl: ext, infoHash: o.infoHash || null, headers,
      needsHeaders: Object.keys(headers).length > 0, subtitles: (o.subtitles || []).filter((s) => s && s.url).map((s) => ({ url: s.url, lang: s.lang || "und" })),
      bingeGroup: hints.bingeGroup || null, quality: quality(name, title) };
  }
  // Sources anticipées : chaque add-on n'est interrogé qu'une fois par titre (fiche, page Sources et épisode suivant partagent
  // la même recherche), elle continue en tâche de fond si on change d'écran, et le résultat reste en mémoire un moment.
  const srcCache = new Map();
  // Pas de 4K dans TVO (décision du 23/12/2026) : écartée dans srcFetch, un seul filtre pour tous les écrans
  const uhdSeen = new Set(); // titres dont une source 4K a été écartée
  const srcFetch = (a, type, videoId, fresh) => {
    const key = `${a.url}|${type}|${videoId}`, c = srcCache.get(key);
    if (c) {
      if (c.p) return c.p;
      if (Date.now() - c.at < (c.items.length ? 600000 : 30000)) return Promise.resolve(c.items); // réponse vide : 30 s seulement, l'add-on peut trouver des sources un peu plus tard
      srcCache.delete(key);
    }
    const p = (async () => {
      let items = [], ok = true;
      if (a.url === FREETV.URL || a.url.startsWith(M3U.P)) { try { items = a.url === FREETV.URL ? await freeStreams(videoId) : await m3uStreams(videoId); } catch { ok = false; } }
      else { try { items = ((await getJson(`${a.url}/stream/${type}/${enc(videoId)}.json`, 60000, {}, fresh ? "reload" : "default")).streams || []).map((s) => parseStream(s, a.manifest.name)).filter(Boolean)
        .filter((s) => { if (s.quality === 4) uhdSeen.add(type + "|" + videoId); return s.quality !== 4; }); } catch { ok = false; } } // 60 s : certains add-ons (ex. WebStreamr) fouillent des sites en direct et répondent lentement
      if (ok) { srcCache.set(key, { at: Date.now(), items }); if (srcCache.size > 300) [...srcCache.keys()].slice(0, 60).forEach((k) => srcCache.delete(k)); }
      else srcCache.delete(key);
      return items;
    })();
    srcCache.set(key, { p });
    return p;
  };
  /** Lance en avance la recherche de sources d'un film ou d'un épisode, sans rien afficher. */
  function prefetchStreams(type, videoId) { if (!videoId) return; try { myAddons().filter((a) => supports(a, "stream", type, videoId)).forEach((a) => srcFetch(a, type, videoId)); } catch { /* */ } }
  function streams(type, videoId, onAddon) {
    subtitles(type, videoId).catch(() => {});
    const list = myAddons().filter((a) => supports(a, "stream", type, videoId));
    return { total: list.length, list, done: Promise.all(list.map(async (a) => {
      // Copie : chaque écran ajoute ses propres repères (_k) sur les sources
      const items = (await srcFetch(a, type, videoId)).map((x) => ({ ...x }));
      onAddon && onAddon(items, a);
      return items;
    })).then((x) => x.flat()) };
  }
  // Français d'abord, puis anglais, puis le reste : le lecteur ne garde que les 20 premiers
  const subRank = (l) => { l = String(l || "").toLowerCase(); return /^(fr|fre|fra|french|fran)/.test(l) ? 0 : /^(en|eng|english)/.test(l) ? 1 : 2; };
  // Sans doublons : même URL retirée, au plus 4 sous-titres par langue, français puis anglais
  function mergeSubs(lists) {
    const seen = new Set(), count = {};
    return lists.flat().filter((s) => {
      if (!s || !s.url || seen.has(s.url)) return false;
      seen.add(s.url);
      const k = subRank(s.lang) + String(s.lang || "und").toLowerCase();
      count[k] = (count[k] || 0) + 1;
      return count[k] <= 4;
    }).map((s, i) => [s, i]).sort((x, y) => subRank(x[0].lang) - subRank(y[0].lang) || x[1] - y[1]).map((x) => x[0]);
  }
  const subCache = new Map();
  function subtitles(type, videoId) {
    const key = type + "|" + videoId;
    if (subCache.has(key)) return subCache.get(key);
    const list = myAddons().filter((a) => supports(a, "subtitles", type, videoId));
    const p = Promise.all(list.map(async (a) => {
      try { return ((await getJson(`${a.url}/subtitles/${type}/${enc(videoId)}.json`, 10000)).subtitles || []).filter((s) => s.url).map((s) => ({ url: s.url, lang: s.lang || "und" })); }
      catch { return []; }
    })).then((res) => {
      return mergeSubs([res.flat()]);
    });
    p.then((r) => { if (!r.length) subCache.delete(key); }, () => subCache.delete(key));
    subCache.set(key, p);
    return p;
  }

  async function refreshAddons() {
    if (S.addons.some(isTvAddon)) { S.addons = cleanAddons(S.addons); saveAddons(); }
    const fresh = await Promise.all(S.addons.map(async (a) => { try { const n = await installAddon(a.url); if (!n.manifest.resources.length) return a; /* réponse vide ou abîmée : on garde l'add-on tel qu'il était */ return a.off ? { ...n, off: true } : n; } catch { return a; } })); // garder l'interrupteur général après actualisation
    // Un add-on ajouté ou retiré pendant l'actualisation reste ajouté ou retiré
    const by = new Map(fresh.map((a) => [a.url, a])); S.addons = S.addons.map((a) => by.get(a.url) || a); saveAddons(false);
  }


  // ------------------------------------------------------------------ synchronisation TV ⇄ téléphone
  const SB = { url: "https://vfxblubjsxwseacmslnu.supabase.co/rest/v1/rpc/", key: "sb_publishable_HojETqgwpBMQ_cjDzMNaAg_WGCFMaED" };
  const syncState = { status: "", busy: null };
  function syncId() {
    let id = LS.get("sync_id", null);
    if (!id) { id = (crypto.randomUUID ? crypto.randomUUID() : "10000000-1000-4000-8000-100000000000".replace(/[018]/g, (c) => (c ^ (Math.random() * 16) >> (c / 4)).toString(16))); LS.set("sync_id", id); }
    return id;
  }
  async function rpc(fn, body, token) {
    const r = await fetch(SB.url + fn, { method: "POST", headers: { apikey: SB.key, Authorization: "Bearer " + (token || SB.key), "Content-Type": "application/json" }, body: JSON.stringify(body) });
    if (!r.ok) { let m = "HTTP " + r.status; try { const j = await r.json(); if (j && j.message) m = j.message; } catch {} throw new Error(m); }
    const t = await r.text();
    return t ? JSON.parse(t) : null;
  }

  // ------------------------------------------------------------------ accès à l'appli : compte obligatoire et validé par l'administrateur
  const STATUS_TXT = { pending: ["Compte en attente de validation", "L'administrateur doit autoriser ton compte. Tu pourras utiliser TVO dès qu'il l'aura validé."],
    disabled: ["Compte désactivé", "L'accès de ce compte a été suspendu par l'administrateur."],
    expired: ["Accès terminé", "La période d'accès de ce compte est terminée. Contacte l'administrateur pour la prolonger."] };
  /** Connexion de la télé : QR code à scanner avec le téléphone, ou code à 6 chiffres. Aucun clavier à utiliser. */
  let tvPoll = null;
  async function screenTvLogin() {
    setTabs(null); clearInterval(tvPoll);
    app.innerHTML = `<div class="tvl">
      <span class="tvl-logo">${LOGO_SVG}</span>
      <div class="tvl-main">
        <div class="tvl-qr" id="tvlQr"><span class="small muted">Préparation du QR code…</span></div>
        <div class="tvl-txt">
          <h1>Connecte ta télé</h1>
          <ol><li>Scanne le QR code avec l'appareil photo de ton téléphone.</li>
            <li>Connecte-toi à ton compte TVO, ou crée-le.</li>
            <li>C'est parti : la télé s'ouvre toute seule.</li></ol>
          <div class="tvl-btns"><button class="btn primary" id="tvlCode">J'ai un code</button><button class="btn" id="tvlNew">Nouveau QR code</button></div>
          <div class="tvl-codebox" id="tvlCodeBox" hidden>
            <span class="small muted">Sur ton téléphone : Réglages › Télévision › Connecter une TV › Afficher un code pour la télé</span>
            <input class="field tv-code" id="tvlIn" inputmode="numeric" maxlength="6" autocomplete="off" placeholder="______">
            <button class="btn primary block" id="tvlGo">Valider</button></div>
          <button class="tvl-link" id="tvlForm">Se connecter avec identifiant et mot de passe</button>
        </div>
      </div></div>`;
    const done = async () => {
      clearInterval(tvPoll);
      let st = "active"; try { const r = await rpc("tvo_device_status", { p_id: syncId() }); st = (r && r.status) || st; } catch {}
      LS.set("acct", { user: "Télé", device: true, role: "user", status: st, checked: Date.now() });
      await syncNow(); toast("Télé connectée ✓"); setHash("#/home"); route();
    };
    const start = async () => {
      clearInterval(tvPoll);
      const rnd = () => [...crypto.getRandomValues(new Uint8Array(32))].map((x) => x.toString(16).padStart(2, "0")).join("");
      const secret = rnd(), key = rnd();
      let code = null;
      try { code = String(await rpc("tvo_login_start", { p_secret: secret, p_key: key }) || ""); } catch { /* */ }
      const box = $("#tvlQr"); if (!box) return;
      if (!/^\d{6}$/.test(code)) { box.innerHTML = `<span class="small muted">QR code indisponible (connexion ?). Utilise « J'ai un code ».</span>`; return; }
      const q = QR(0, "M"); q.addData(`https://mansstyle59.github.io/VOoTV/connect/?code=${code}&k=${key}`); q.make();
      box.innerHTML = q.createSvgTag({ cellSize: 6, margin: 2, scalable: true });
      tvPoll = setInterval(async () => {
        if (!$("#tvlQr")) return clearInterval(tvPoll);
        try { const id = await rpc("tvo_login_poll", { p_code: code, p_secret: secret }); if (id) { LS.set("sync_id", String(id)); done(); } } catch { /* */ }
      }, 3000);
      setTimeout(() => clearInterval(tvPoll), 10 * 60 * 1000);
    };
    $("#tvlNew").addEventListener("click", start);
    $("#tvlCode").addEventListener("click", () => { const b = $("#tvlCodeBox"); b.hidden = !b.hidden; if (!b.hidden) $("#tvlIn").focus(); });
    const claim = async () => {
      const c = ($("#tvlIn").value || "").replace(/\D/g, ""); if (c.length !== 6) return toast("Tape les 6 chiffres affichés sur ton téléphone");
      try { if (await pairClaim(c)) done(); else toast("Code incorrect ou expiré", 3500); } catch (e) { toast(e.message, 3500); }
    };
    $("#tvlGo").addEventListener("click", claim); $("#tvlIn").addEventListener("keydown", (e) => { if (e.key === "Enter") claim(); });
    $("#tvlForm").addEventListener("click", () => { sessionStorage.setItem("tvo.form", "1"); clearInterval(tvPoll); screenAuth(); });
    start();
    setTimeout(() => { const b = $("#tvlCode"); if (b) b.focus(); }, 200);
  }
  /** Affiches du mur, renouvelées une fois par jour. Jamais de films d'horreur ; profil enfant : seulement des titres pour enfants. */
  async function wallRefresh(kids) {
    const k = kids ? "authwall_kids" : "authwall", c = LS.get(k, { t: 0, p: [] });
    if (c.v === (kids ? 3 : 2) && Date.now() - c.t < 864e5 && c.p.length) return null;
    const ds = await Promise.all((kids
      ? [1, 2].map((page) => tget("/discover/movie", { with_genres: "16,10751", without_genres: "27,53,80,18", sort_by: "popularity.desc", "vote_count.gte": "200", page, ...KIDS_G }))
      : [tget("/trending/movie/week"), tget("/trending/tv/week"), tget("/movie/popular"), tget("/tv/popular")]).map((q) => q.catch(() => ({}))));
    if (kids) { const all = ds.flatMap((d) => d.results || []), ok = new Set((await filterKids(all.map((o) => tpreview(o, "movie")))).map((m) => m.id)); ds.length = 0; ds.push({ results: all.filter((o) => ok.has("tmdb:movie:" + o.id)) }); }
    const p = [...new Set(ds.flatMap((d) => (d.results || []).filter((x) => !(x.genre_ids || []).includes(27)).map((x) => x.poster_path)).filter(Boolean))].slice(0, 60);
    if (!p.length) return null;
    LS.set(k, { v: kids ? 3 : 2, t: Date.now(), p });
    return p;
  }
  /** Fond de l'écran de connexion : mur d'affiches de films tendance qui défile doucement. */
  function authWall() {
    const draw = (posters) => {
      const w = $("#authWall"); if (!w || !posters.length) return;
      // Films et séries, ordre aléatoire à chaque ouverture, chaque rangée avec d'autres affiches
      const mix = posters.slice().sort(() => Math.random() - .5);
      const rows = [0, 1, 2, 3].map((r) => { const l = mix.slice(r * 8).concat(mix).slice(0, 10); return l.concat(l); });
      w.innerHTML = rows.map((l, r) => `<div class="aw-row${r % 2 ? " rev" : ""}">${l.map((p) => `<img src="https://image.tmdb.org/t/p/w185${p}" alt="" loading="lazy" decoding="async">`).join("")}</div>`).join("");
    };
    const cached = LS.get("authwall", { t: 0, p: [] });
    setTimeout(() => draw(cached.p), 0); // l'élément n'existe pas encore au moment où le HTML est construit
    wallRefresh(false).then((p) => { if (p && !cached.p.length) draw(p); }).catch(() => {});
    return `<div class="auth-wall" id="authWall" aria-hidden="true"></div><div class="auth-shade" aria-hidden="true"></div>`;
  }
  const AU_ICON = {
    user: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="8" r="4"/><path d="M4 21a8 8 0 0 1 16 0"/></svg>',
    lock: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><rect x="4" y="10" width="16" height="11" rx="2.5"/><path d="M8 10V7a4 4 0 0 1 8 0v3"/></svg>',
    mail: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><rect x="3" y="5" width="18" height="14" rx="2.5"/><path d="m4 7 8 6 8-6"/></svg>',
    eye: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/></svg>',
  };
  /** Scanner le QR code famille avec l'appareil photo (lecture dans l'appli, rien n'est envoyé). */
  async function scanFamilyQr() {
    const native = !!(window.Capacitor && Capacitor.isNativePlatform && Capacitor.isNativePlatform());
    if (native && SHELL < CAM_SINCE) return toast("Pour scanner, installe la dernière version de l'appli TVO. En attendant, touche « Taper le code ».", 5000);
    if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) return toast("Appareil photo indisponible ici : tape le code à 6 chiffres.", 4000);
    if (!window.jsQR) { try { await new Promise((ok, ko) => { const sc = document.createElement("script"); sc.src = "jsqr.js"; sc.onload = ok; sc.onerror = ko; document.head.appendChild(sc); }); } catch { return toast("Scanner indisponible : tape le code à 6 chiffres.", 4000); } }
    const box = document.createElement("div"); box.className = "qr-scan";
    box.innerHTML = `<video playsinline muted autoplay></video><div class="qs-frame"></div><div class="qs-txt">Vise le QR code affiché dans Réglages › Inviter ma famille</div><button class="btn" id="qsX">Annuler</button>`;
    document.body.appendChild(box);
    let stream = null, stop = false;
    const close = () => { stop = true; if (stream) stream.getTracks().forEach((t) => t.stop()); box.remove(); };
    $("#qsX").addEventListener("click", close);
    try { stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment" }, audio: false }); }
    catch { close(); return toast("Accès à l'appareil photo refusé : autorise-le dans les réglages du téléphone, ou tape le code.", 5000); }
    const v = box.querySelector("video"); v.srcObject = stream; try { await v.play(); } catch { /* */ }
    const c = document.createElement("canvas"), g = c.getContext("2d", { willReadFrequently: true });
    const tick = () => {
      if (stop) return;
      if (v.videoWidth) {
        const w = 480, h = Math.round(v.videoHeight * w / v.videoWidth); c.width = w; c.height = h; g.drawImage(v, 0, 0, w, h);
        const r = window.jsQR(g.getImageData(0, 0, w, h).data, w, h, { inversionAttempts: "dontInvert" });
        const code = r && ((String(r.data).match(/join\/(\d{6})/) || [])[1] || (/^\s*\d{6}\s*$/.test(r.data) ? r.data.trim() : null));
        if (code) { close(); if (navigator.vibrate) navigator.vibrate(60); joinFamily(code); return; }
        if (r) { const t = box.querySelector(".qs-txt"); if (t) t.textContent = "Ce QR code n'est pas un code famille TVO"; }
      }
      requestAnimationFrame(tick);
    };
    tick();
  }
  /** Code famille : rejoint le compte de la personne qui a affiché le code (sans identifiant ni mot de passe). */
  let pendingJoin = null;
  async function joinFamily(code) {
    toast("Connexion…");
    try {
      if (!(await pairClaim(code))) { toast("Code incorrect ou expiré : demande un nouveau code", 4000); return false; }
      let st = "active"; try { const r = await rpc("tvo_device_status", { p_id: syncId() }); st = (r && r.status) || st; } catch {}
      LS.set("acct", { user: "Compte famille", device: true, role: "user", status: st, checked: Date.now() });
      toast("Connecté au compte ✓ Choisis ton profil"); setHash("#/profiles"); route(); return true;
    } catch (e) { toast(String(e.message || "Pas de connexion"), 4000); return false; }
  }
  function screenAuth() {
    setTabs(null);
    let mode = "in";
    // Sur une télé, la version téléphone n'est pas adaptée : on indique la bonne appli (connexion par QR code ou code).
    const onTv = /Android/i.test(navigator.userAgent) && (/\b(TV|AFT\w*|BRAVIA|SmartTV|GoogleTV|Chromecast)\b/i.test(navigator.userAgent) || (navigator.maxTouchPoints === 0 && innerWidth >= 900));
    if (onTv && !sessionStorage.getItem("tvo.form")) return screenTvLogin();
    app.innerHTML = `<div class="auth auth2">${authWall()}
      <div class="auth-hero"><span class="auth-logo">${LOGO_SVG}</span>
        <h1 class="auth-title">Tous tes films et séries, <br>au même endroit.</h1>
        <p class="auth-tag">Films, séries et TV en direct, sur ton téléphone, ta télé et ton ordinateur.</p>
        <div class="auth-pills"><span>Reprise où tu t'es arrêté</span><span>Ma liste synchronisée</span><span>Profils famille</span></div></div>
      <div class="auth-card">
        <h2 class="auth-h" id="auH">Bon retour 👋</h2>
        <div class="seg wide" id="auSeg"><button class="on" data-m="in">Se connecter</button><button data-m="up">Créer un compte</button></div>
        <label class="au-field"><span class="au-ic">${AU_ICON.user}</span><input id="auUser" autocapitalize="off" autocorrect="off" spellcheck="false" autocomplete="username" placeholder="Identifiant" aria-label="Identifiant"></label>
        <label class="au-field"><span class="au-ic">${AU_ICON.lock}</span><input id="auPass" type="password" autocomplete="current-password" placeholder="Mot de passe" aria-label="Mot de passe">
          <button type="button" class="au-eye" id="auEye" aria-label="Afficher le mot de passe">${AU_ICON.eye}</button></label>
        <div class="pmeter" id="auM" hidden><i></i><span></span></div>
        <label class="au-field" id="auPass2W" hidden><span class="au-ic">${AU_ICON.lock}</span><input id="auPass2" type="password" autocomplete="new-password" placeholder="Confirme le mot de passe" aria-label="Confirme le mot de passe"></label>
        <label class="au-field" id="auMailW" hidden><span class="au-ic">${AU_ICON.mail}</span><input id="auMail" type="email" inputmode="email" autocapitalize="off" autocomplete="email" placeholder="E-mail (prévenu à l'activation)" aria-label="E-mail"></label>
        <input type="checkbox" id="auShow" hidden>
        <label class="small muted showpw" id="auCgu" hidden><input type="checkbox" id="auAccept"> J'accepte les <a href="#/legal/terms">conditions d'utilisation</a> et la <a href="#/legal/privacy">politique de confidentialité</a></label>
        <button class="btn primary block" id="auGo">Se connecter</button>
        <div id="auMsg" class="small" style="color:#ff8a8a;min-height:16px"></div>
      </div>
      <div class="auth-card fam-join">
        <div class="small muted fam-t">Rejoindre un compte de la famille</div><div class="two-btn"><button class="btn" id="famScan">Scanner le QR</button><button class="btn" id="famIn">Taper le code</button></div>
        <div id="famInBox" hidden><div class="small muted">Demande le code à la personne qui a le compte (Réglages › Inviter ma famille).</div>
          <input class="field tv-code" id="famCode" inputmode="numeric" maxlength="7" autocomplete="one-time-code" placeholder="______">
          <button class="btn primary block" id="famJoin">Rejoindre le compte</button></div>
      </div>
      <p class="small muted auth-note">Un nouveau compte doit être validé par l'administrateur avant de pouvoir regarder.</p>
      <div class="legal-links"><a href="#/legal/help">Aide</a><a href="#/legal/terms">Conditions</a><a href="#/legal/privacy">Confidentialité</a><a href="#/legal/about">À propos</a></div></div>`;
    const setMode = (m) => { mode = m; $("#auSeg").querySelectorAll("button").forEach((x) => x.classList.toggle("on", x.dataset.m === m));
      ["auPass2W", "auM", "auCgu", "auMailW"].forEach((k) => ($("#" + k).hidden = m !== "up")); $("#auGo").textContent = m === "up" ? "Créer mon compte" : "Se connecter"; $("#auMsg").textContent = "";
      $("#auH").textContent = m === "up" ? "Crée ton compte" : "Bon retour 👋"; };
    $("#auSeg").addEventListener("click", (e) => { const b = e.target.closest("[data-m]"); if (b) setMode(b.dataset.m); });
    $("#famScan").addEventListener("click", scanFamilyQr);
    $("#famIn").addEventListener("click", () => { const b = $("#famInBox"); b.hidden = !b.hidden; if (!b.hidden) $("#famCode").focus(); });
    const famJoin = async () => { const c = ($("#famCode").value || "").replace(/\D/g, ""); if (c.length !== 6) return toast("Le code fait 6 chiffres");
      $("#famJoin").disabled = true; if (!(await joinFamily(c))) $("#famJoin").disabled = false; };
    $("#famJoin").addEventListener("click", famJoin); $("#famCode").addEventListener("keydown", (e) => { if (e.key === "Enter") famJoin(); });
    if (pendingJoin) { const c = pendingJoin; pendingJoin = null; $("#famInBox").hidden = false; $("#famCode").value = c; famJoin(); }

    $("#auEye").addEventListener("click", (e) => { e.preventDefault(); const show = $("#auPass").type === "password";
      ["auPass", "auPass2"].forEach((k) => ($("#" + k).type = show ? "text" : "password")); $("#auEye").classList.toggle("on", show); });
    $("#auPass").addEventListener("keydown", (e) => { if (e.key === "Enter" && mode === "in") $("#auGo").click(); });
    $("#auPass").addEventListener("input", () => { const v = $("#auPass").value, pb = passProblem($("#auUser").value, v), sc = passScore(v);
      $("#auM").dataset.s = v ? (pb ? 0 : sc) : ""; $("#auM span").textContent = !v ? "" : pb || ["", "Faible", "Moyen", "Bon", "Excellent"][Math.max(1, sc)]; });
    $("#auGo").addEventListener("click", async () => {
      const u = $("#auUser").value, pw = $("#auPass").value, b = $("#auGo"); $("#auMsg").textContent = "";
      if (mode === "up") { if (pw !== $("#auPass2").value) return ($("#auMsg").textContent = "Les mots de passe ne correspondent pas");
        if (!$("#auAccept").checked) return ($("#auMsg").textContent = "Accepte les conditions pour créer ton compte"); }
      b.disabled = true; b.textContent = "Patiente…";
      try { if (mode === "up") await acctRegister(u, pw, $("#auMail").value.trim()); else await acctLogin(u, pw); LS.set("cgu", Date.now()); setHash("#/profiles"); route(); }
      catch (e) { $("#auMsg").textContent = String(e.message || "").replace(/^HTTP \d+$/, "Pas de connexion internet"); b.disabled = false; b.textContent = mode === "up" ? "Créer mon compte" : "Se connecter"; }
    });
  }
  function screenBlocked() {
    setTabs(null);
    const a = acct() || {}; const [t, d] = STATUS_TXT[a.status] || ["Accès impossible", "Vérifie ta connexion internet."];
    app.innerHTML = `<div class="auth auth2">${authWall()}<div class="auth-hero"><span class="auth-logo">${LOGO_SVG}</span></div><div class="auth-card" style="text-align:center">
      <b style="font-size:20px">${esc(t)}</b><p class="small muted" style="margin:0">${esc(d)}</p><p class="small" style="margin:0;color:var(--cyan)">Compte « ${esc(a.user || "")} »</p>
      <button class="btn primary block" id="blkRetry">Vérifier à nouveau</button><button class="btn block" id="blkOut">Changer de compte</button></div>
      <div class="legal-links"><a href="#/legal/help">Aide</a><a href="#/legal/terms">Conditions</a><a href="#/legal/privacy">Confidentialité</a></div></div>`;
    $("#blkRetry").addEventListener("click", async () => { await acctRefresh(); if (acctOk()) { toast("Compte validé ✓"); setHash("#/profiles"); } route(); });
    $("#blkOut").addEventListener("click", () => { acctLogout(); route(); });
  }

  // ------------------------------------------------------------------ gestion des comptes (administrateur)
  async function screenAccounts() {
    setTabs(null);
    const back = `<button class="icon-btn" onclick="history.back()" aria-label="Retour">${ICON.back}</button>`;
    if (!isAccountAdmin() || !isAdmin(S.profile)) { app.innerHTML = header("Gestion des comptes", back) + `<div class="empty">Réservé au profil administrateur.</div>`; return; }
    app.innerHTML = header("Gestion des comptes", back) + `
      <div class="acc-intro pad"><div class="acc-kpi" id="acK"></div>
        <button class="btn primary acc-new" id="acNew">${ICON.plus} Créer un compte</button>
        <details class="acc-help"><summary>Compte ou profil, quelle différence ?</summary>
          <p><b>Un compte</b> = une connexion (identifiant + mot de passe) pour une famille ou une personne : c'est lui qui a une durée d'accès, peut être bloqué, et reçoit (ou non) tes add-ons.</p>
          <p><b>Un profil</b> = une personne à l'intérieur d'un compte (avatar, Ma liste, reprise). Le profil administrateur, c'est toi, Denis : lui seul gère les comptes.</p></details></div>
      <div class="acc-top"><div class="acc-seg" id="acF"></div>
      <label class="acc-search">${ICON.search || ""}<input id="acQ" type="search" placeholder="Rechercher un compte" autocomplete="off" autocapitalize="none"></label></div>
      <div class="acc-list" id="acL"><div class="empty small">Chargement…</div></div>`;
    let list = [], f = null, q = "";
    const load = async () => { try { list = await rpc("tvo_admin_users", { p_token: acct().token }) || []; } catch (e) { $("#acL").innerHTML = `<div class="empty small">${esc(e.message)}</div>`; return; }
      if (!f) f = list.some((u) => u.eff === "pending") ? "pending" : "active"; draw(); };
    const when = (t) => (t ? new Date(t).toLocaleDateString("fr-FR", { day: "numeric", month: "short", year: "numeric" }) : "—");
    const ago = (t) => { if (!t) return "jamais"; const d = Math.floor((Date.now() - new Date(t)) / 864e5); return d <= 0 ? "aujourd'hui" : d === 1 ? "hier" : `il y a ${d} j`; };
    const lab = { active: ["Actif", "ok"], pending: ["En attente", "trial"], disabled: ["Désactivé", "off"], expired: ["Expiré", "off"] };
    const me = (acct() || {}).user;
    const draw = () => {
      const groups = [["pending", "En attente"], ["active", "Actifs"], ["off", "Bloqués"]];
      const inG = (u, g) => (g === "off" ? u.eff === "disabled" || u.eff === "expired" : u.eff === g);
      const soon = list.filter((u) => u.eff === "active" && u.expires_at && new Date(u.expires_at) - Date.now() < 7 * 864e5).length;
      $("#acK").innerHTML = [[list.filter((u) => u.role !== "admin").length, "comptes"], [list.filter((u) => u.eff === "active" && u.role !== "admin").length, "actifs"],
        [list.filter((u) => u.eff === "pending").length, "en attente"], [soon, "finissent sous 7 j"]].map(([n, t], i) => `<span class="${i === 2 && n ? "warn" : i === 3 && n ? "soon" : ""}"><b>${n}</b>${t}</span>`).join("");
      $("#acF").innerHTML = groups.map(([g, l]) => { const n = list.filter((u) => inG(u, g)).length;
        return `<button class="${f === g ? "on" : ""}" data-f="${g}">${l}${n ? `<i class="${g}">${n}</i>` : ""}</button>`; }).join("");
      const l = list.filter((u) => inG(u, f) && (!q || u.user.includes(q) || (u.email || "").toLowerCase().includes(q)));
      const durations = [[3, "3 jours"], [7, "7 jours"], [30, "1 mois"], [365, "1 an"], [0, "Illimité"]];
      const rows = l.map((u) => {
        const admin = u.role === "admin", self = u.user === me;
        const [st, cls] = admin ? ["Admin", "admin"] : lab[u.eff] || [u.eff, "std"];
        const left = u.expires_at ? Math.ceil((new Date(u.expires_at) - Date.now()) / 864e5) : null;
        const access = admin || (u.status === "active" && !u.expires_at) ? "Illimité" : left !== null ? (left > 0 ? `${left} jour${left > 1 ? "s" : ""} restant${left > 1 ? "s" : ""}` : "Terminé") : "Non autorisé";
        const sub = u.eff === "pending" ? `Demande du ${when(u.created_at)}` : `${access} · vu ${ago(u.last_seen)}`;
        return `<details class="acc-row ${cls}">
          <summary><span class="acc-av">${esc(u.user.slice(0, 1).toUpperCase())}</span>
            <span class="acc-tx"><b>${esc(u.user)}${self ? `<em>Toi</em>` : ""}</b><small>${esc(sub)}</small></span>
            <span class="acc-st ${cls}">${esc(st)}</span><i class="acc-chev"></i></summary>
          <div class="acc-more">
            <div class="acc-profs"><span class="acc-pl">Profils de ce compte</span>${(u.profiles || []).length ? u.profiles.map((x) => `<span class="acc-pchip ${x.admin ? "adm" : ""}">${esc(x.name)}${x.kids ? " · enfant" : ""}${x.admin ? " · principal" : ""}</span>`).join("") : `<span class="small muted">Aucun profil créé pour l'instant</span>`}</div>
            <dl><div><dt>E-mail</dt><dd>${u.email ? esc(u.email) : "Non renseigné"}</dd></div>
              <div><dt>Accès</dt><dd>${u.expires_at && left > 0 ? `Jusqu'au ${when(u.expires_at)}` : esc(access)}</dd></div>
              <div><dt>Inscrit</dt><dd>${when(u.created_at)}</dd></div>
              <div><dt>Dernière visite</dt><dd>${ago(u.last_seen)}</dd></div></dl>
            <button class="acc-act" data-view="${esc(u.user)}"><span><b>Voir l'activité</b><small>Ce que chaque profil a regardé, temps passé, épisodes</small></span><i></i></button>
            ${self && !u.email ? `<button class="acc-link" data-myemail="1">Ajouter mon e-mail</button>` : ""}
            ${admin ? "" : `<p class="acc-sub">${u.eff === "pending" ? "Autoriser pour" : "Durée d'accès"}</p>
            <div class="acc-dur">${durations.map(([d, t]) => `<button data-act="${esc(u.user)}|active|${d}">${t}</button>`).join("")}</div>
            <button class="acc-share ${u.share_addons ? "on" : ""}" data-shareacc="${esc(u.user)}|${u.share_addons ? "0" : "1"}"><span><b>Accès à mes add-ons</b><small>${u.share_addons ? "Ce compte utilise les add-ons et sources que tu partages" : "Donner à ce compte les add-ons que tu partages"}</small></span><i></i></button>
            <div class="acc-links">
              ${u.email ? `<button class="acc-link" data-mail="${esc(u.user)}">Envoyer un mail</button>` : ""}
              <button class="acc-link" data-pass="${esc(u.user)}">Nouveau mot de passe</button>
              ${u.status === "disabled" ? `<button class="acc-link" data-act="${esc(u.user)}|active|">Réactiver</button>` : u.eff !== "pending" ? `<button class="acc-link" data-act="${esc(u.user)}|disabled|">Désactiver</button>` : ""}
              <button class="acc-link danger" data-del="${esc(u.user)}">Supprimer</button></div>`}
          </div></details>`; }).join("");
      $("#acL").innerHTML = rows ? `<div class="acc-group">${rows}</div>` : `<div class="acc-empty">${q ? "Aucun compte ne correspond." : f === "pending" ? "Aucune demande en attente." : "Aucun compte ici."}</div>`;
    };
    // Créer un compte (déjà autorisé) : identifiant, mot de passe, durée, accès aux add-ons
    const sheet = (html) => { closeSheet(); const o = document.createElement("div"); o.className = "acc-modal"; o.innerHTML = `<div class="acc-card" role="dialog" aria-modal="true"><button class="acc-x" aria-label="Fermer">✕</button>${html}</div>`;
      o.addEventListener("click", (e) => { if (e.target === o || e.target.closest(".acc-x")) closeSheet(); }); document.body.appendChild(o); setTimeout(() => { const i = o.querySelector("input"); if (i) i.focus(); }, 50); };
    const closeSheet = () => document.querySelectorAll(".acc-modal").forEach((x) => x.remove());
    const genPass = () => { const c = "abcdefghjkmnpqrstuvwxyz23456789"; let r = ""; const a = new Uint32Array(10); crypto.getRandomValues(a); a.forEach((x) => { r += c[x % c.length]; }); return r; };
    $("#acNew").addEventListener("click", () => {
      const durs = [[3, "3 jours"], [7, "7 jours"], [30, "1 mois"], [365, "1 an"], [0, "Illimité"]];
      sheet(`<div class="acc-form"><h3>Nouveau compte</h3>
        <label>Identifiant<input id="nfU" autocapitalize="none" autocomplete="off" placeholder="ex. sylvain" maxlength="24"></label>
        <label>Mot de passe<input id="nfP" autocomplete="off" value="${genPass()}"></label>
        <label>E-mail (facultatif)<input id="nfE" type="email" autocapitalize="none" placeholder="pour lui envoyer ses accès"></label>
        <span class="acc-sub">Durée d'accès</span><div class="acc-dur" id="nfD">${durs.map(([d, t]) => `<button data-d="${d}" class="${d === 0 ? "on" : ""}">${t}</button>`).join("")}</div>
        <label class="acc-share on" id="nfS"><span><b>Accès à mes add-ons</b><small>Il utilise les add-ons et sources que tu partages</small></span><i></i></label>
        <button class="btn primary block" id="nfGo">Créer le compte</button>
        <p class="small muted">Il se connecte avec cet identifiant et ce mot de passe, puis crée ses profils (lui, ses enfants…).</p></div>`);
      let days = 0, share = true;
      $("#nfD").addEventListener("click", (e) => { const b = e.target.closest("[data-d]"); if (!b) return; days = +b.dataset.d; $("#nfD").querySelectorAll("button").forEach((x) => x.classList.toggle("on", x === b)); });
      $("#nfS").addEventListener("click", () => { share = !share; $("#nfS").classList.toggle("on", share); });
      $("#nfGo").addEventListener("click", async () => {
        const u = $("#nfU").value.trim().toLowerCase(), pass = $("#nfP").value, em = $("#nfE").value.trim();
        try { await rpc("tvo_admin_create", { p_token: acct().token, p_user: u, p_pass: pass, p_days: days, p_share: share, p_email: em || null });
          if (share) { autoShare(); publishShared(); }
          try { await navigator.clipboard.writeText(`Identifiant : ${u}\nMot de passe : ${pass}`); } catch { /* */ }
          closeSheet(); toast(`Compte « ${u} » créé ✓ · identifiant et mot de passe copiés`, 4500); f = "active"; load();
        } catch (err) { toast(err.message, 4000); }
      });
    });
    $("#acQ").addEventListener("input", (e) => { q = e.target.value.trim().toLowerCase(); draw(); });
    $("#acF").addEventListener("click", (e) => { const b = e.target.closest("[data-f]"); if (b) { f = b.dataset.f; draw(); } });
    // Message prêt à envoyer : s'ouvre dans Gmail (ou l'appli Mail), l'administrateur n'a plus qu'à appuyer sur Envoyer
    const mailFor = (u) => {
      const ok = u.eff === "active", end = u.expires_at ? new Date(u.expires_at).toLocaleDateString("fr-FR", { day: "numeric", month: "long", year: "numeric" }) : null;
      const subject = ok ? "Ton compte TVO est activé" : "Ton compte TVO";
      const body = ok ? `Bonjour ${u.user},\n\nBonne nouvelle : ton compte TVO est activé${end ? ` jusqu'au ${end}` : ""}.\nTu peux maintenant te connecter avec ton identifiant « ${u.user} » sur ton téléphone, ta télé ou ton Mac.\n\nBon visionnage !\nL'équipe TVO`
        : `Bonjour ${u.user},\n\nNous avons bien reçu ta demande de compte TVO. Elle est en cours de traitement.\n\nL'équipe TVO`;
      return { to: u.email, subject, body };
    };
    $("#acL").addEventListener("click", async (e) => {
      if (e.target.closest("[data-myemail]")) { const v = prompt("Ton adresse e-mail"); if (!v) return;
        try { await rpc("tvo_set_email", { p_token: acct().token, p_email: v.trim() }); toast("E-mail enregistré ✓"); load(); } catch (err) { toast(err.message, 4000); } return; }
      const vw = e.target.closest("[data-view]"); if (vw) { go("#/activity/" + enc(vw.dataset.view)); return; }
      const mb = e.target.closest("[data-mail]"), mc = e.target.closest("[data-mcopy]");
      if (mb || mc) { const u = list.find((x) => x.user === (mb || mc).dataset[mb ? "mail" : "mcopy"]); if (!u) return; const ml = mailFor(u);
        if (mc) { try { await navigator.clipboard.writeText(`À : ${ml.to}\nObjet : ${ml.subject}\n\n${ml.body}`); toast("Message copié ✓"); } catch { toast("Copie impossible"); } return; }
        const gm = `https://mail.google.com/mail/?view=cm&fs=1&to=${enc(ml.to)}&su=${enc(ml.subject)}&body=${enc(ml.body)}`;
        actionSheet("Envoyer le mail à " + ml.to, [
          { label: "Ouvrir dans Gmail", icon: ICON.doc, run: () => window.open(gm, "_blank") },
          { label: "Ouvrir dans l'appli Mail", icon: ICON.doc, run: () => { location.href = `mailto:${ml.to}?subject=${enc(ml.subject)}&body=${enc(ml.body)}`; } },
        ]); return; }
      const pw = e.target.closest("[data-pass]");
      if (pw) { const u = pw.dataset.pass, np = prompt(`Nouveau mot de passe pour « ${u} » (8 caractères minimum). Ses appareils seront déconnectés.`, genPass()); if (!np) return;
        try { await rpc("tvo_admin_reset_pass", { p_token: acct().token, p_user: u, p_pass: np }); try { await navigator.clipboard.writeText(np); } catch { /* */ }
          toast(`Mot de passe changé pour ${u} (copié) ✓`, 4000); } catch (err) { toast(err.message, 4000); } return; }
      const sh = e.target.closest("[data-shareacc]");
      if (sh) { const [u, on] = sh.dataset.shareacc.split("|");
        try { await rpc("tvo_admin_share", { p_token: acct().token, p_user: u, p_on: on === "1" }); if (on === "1") { autoShare(); await publishShared(); }
          toast(on === "1" ? `${u} a maintenant accès à tes add-ons ✓` : `Accès aux add-ons retiré pour ${u}`);
          const keep = [...$("#acL").querySelectorAll("details[open] .acc-av")].map((x) => x.closest("details").querySelector("b").firstChild.textContent);
          await load(); $("#acL").querySelectorAll("details").forEach((d2) => { if (keep.includes(d2.querySelector("b").firstChild.textContent)) d2.open = true; });
          if (!shareUrls().length) toast("Aucun add-on à lien à partager : ajoute-en dans Réglages › Add-ons", 5000);
        } catch (err) { toast(err.message, 4000); } return; }
      const a = e.target.closest("[data-act]"), d = e.target.closest("[data-del]");
      try {
        if (a) { const [u, st, days] = a.dataset.act.split("|");
          await rpc("tvo_admin_set", { p_token: acct().token, p_user: u, p_status: st, p_days: days === "" ? null : +days, p_note: null });
          toast(st === "disabled" ? "Compte désactivé" : +days ? `Accès autorisé pour ${days} jours ✓` : "Accès autorisé ✓"); await load();
          const uu = list.find((x) => x.user === u); if (st === "active" && uu && uu.email) setTimeout(() => { const b = $("#acL").querySelector(`[data-mail="${CSS.escape(u)}"]`); if (b) b.click(); }, 300); }
        if (d && confirm(`Supprimer définitivement le compte « ${d.dataset.del} » et toutes ses données ?`)) { await rpc("tvo_admin_delete", { p_token: acct().token, p_user: d.dataset.del }); toast("Compte supprimé"); load(); }
      } catch (err) { toast(err.message, 4000); }
    });
    load();
  }

  // ------------------------------------------------------------------ activité d'un compte (administrateur : lecture seule)
  async function screenActivity(user, preP) {
    setTabs(null);
    const back = `<button class="icon-btn" onclick="history.back()" aria-label="Retour">${ICON.back}</button>`;
    user = decodeURIComponent(user || "");
    const mine = user === "__me"; // profils de MON compte : données locales (déjà synchronisées entre appareils), réservé au profil principal
    if (mine ? !isAdmin(S.profile) : (!isAccountAdmin() || !isAdmin(S.profile))) { app.innerHTML = header("Activité", back) + `<div class="empty">Réservé au profil principal.</div>`; return; }
    let d;
    if (mine) { user = (acct() && acct().user) || "Mon compte"; d = { profiles: S.profiles, prog: Object.fromEntries(S.profiles.map((p) => [p.id, Object.fromEntries(LS.get("prog." + p.id, []).map((x) => [x.videoId, x]))])) }; }
    else {
      app.innerHTML = header("Activité · " + esc(user), back) + `<div class="empty small">Chargement…</div>`;
      try { d = await rpc("tvo_admin_activity", { p_token: acct().token, p_user: user }); } catch (e) { app.innerHTML = header("Activité", back) + `<div class="empty small">${esc(e.message)}</div>`; return; }
    }
    const profs = (d && d.profiles) || [], progAll = (d && d.prog) || {};
    const fin = (x) => finished(x);
    const stats = (pid) => {
      const list = Object.values(progAll[pid] || {}).filter((x) => x && x.videoId);
      const movies = list.filter((x) => x.type === "movie" && fin(x));
      const eps = list.filter((x) => x.type !== "movie" && fin(x));
      const shows = new Set(list.filter((x) => x.type !== "movie").map((x) => x.metaId));
      const ms = list.reduce((n, x) => n + Math.max(0, Math.min(x.position || 0, x.duration || x.position || 0)), 0);
      const last = list.reduce((m, x) => Math.max(m, x.updatedAt || 0), 0);
      return { list, movies: movies.length, eps: eps.length, shows: shows.size, hours: ms / 3600000, last };
    };
    const fmtH = (h) => (h < 1 ? Math.round(h * 60) + " min" : (h < 10 ? h.toFixed(1).replace(".", ",") : Math.round(h)) + " h");
    const ago = (t) => { if (!t) return "jamais"; const m = Math.floor((Date.now() - t) / 60000); if (m < 2) return "à l'instant"; if (m < 60) return `il y a ${m} min`; const h = Math.floor(m / 60); if (h < 24) return `il y a ${h} h`; const j = Math.floor(h / 24); return j === 1 ? "hier" : `il y a ${j} j`; };
    let cur = profs.length ? ((preP && profs.some((p) => p.id === decodeURIComponent(preP))) ? decodeURIComponent(preP) : profs[0].id) : null, filt = "all";
    const draw = () => {
      const all = profs.map((p) => ({ p, s: stats(p.id) }));
      const tot = all.reduce((n, x) => ({ movies: n.movies + x.s.movies, eps: n.eps + x.s.eps, shows: n.shows + x.s.shows, hours: n.hours + x.s.hours }), { movies: 0, eps: 0, shows: 0, hours: 0 });
      const sel = all.find((x) => x.p.id === cur) || all[0];
      const tile = (n, l, ic) => `<div class="act-tile"><span class="act-ti">${ic}</span><b>${n}</b><small>${l}</small></div>`;
      let body = "";
      if (!all.length) body = `<div class="act-empty">Aucun profil sur ce compte pour l'instant.</div>`;
      else {
        const { p, s } = sel;
        const items = s.list.filter((x) => filt === "all" || (filt === "movie" ? x.type === "movie" : x.type !== "movie")).sort((a, b) => (b.updatedAt || 0) - (a.updatedAt || 0)).slice(0, 60);
        // Une carte par titre (une série = un seul poster, avec son dernier épisode)
        const seen = new Set(), cards = items.filter((x) => (seen.has(x.metaId) ? false : seen.add(x.metaId))).slice(0, 24);
        body = `
        <div class="act-who">${avatar(p)}<div><b>${esc(p.name)}</b><small>${p.kids ? "Profil enfant · " : ""}Dernière activité ${esc(ago(s.last))}</small></div></div>
        <div class="act-tiles">${tile(s.movies, s.movies > 1 ? "films vus" : "film vu", ICON.movie)}${tile(s.shows, s.shows > 1 ? "séries suivies" : "série suivie", ICON.series)}${tile(s.eps, s.eps > 1 ? "épisodes vus" : "épisode vu", ICON.play)}${tile(fmtH(s.hours), "temps regardé", ICON.bolt)}</div>
        <div class="act-hd"><h3>Derniers visionnages</h3><div class="act-seg" id="actF">${[["all", "Tout"], ["movie", "Films"], ["series", "Séries"]].map(([k, l]) => `<button class="${filt === k ? "on" : ""}" data-f="${k}">${l}</button>`).join("")}</div></div>
        ${cards.length ? `<div class="act-grid">${cards.map((x) => { const fr = fraction(x), done = fin(x), img = x.poster || x.background || "";
          return `<button class="act-card" data-t="${esc(x.type)}|${esc(x.metaId)}|${esc(x.videoId)}">
            <span class="act-poster">${img ? `<img src="${esc(img)}" alt="" loading="lazy" decoding="async" onerror="this.remove()">` : `<em>${esc((x.name || "?").slice(0, 1))}</em>`}
              <i class="act-badge ${done ? "ok" : ""}">${done ? "Vu" : Math.round(fr * 100) + " %"}</i>${!done && fr > 0 ? `<i class="act-bar" style="width:${Math.round(fr * 100)}%"></i>` : ""}</span>
            <b>${esc(x.name || "Sans titre")}</b><small>${esc(x.type === "movie" ? "Film" : "Série")} · ${esc(ago(x.updatedAt))}</small></button>`; }).join("")}</div>`
          : `<div class="act-empty">Rien de regardé pour l'instant.</div>`}`;
      }
      app.innerHTML = header("Activité", back) + `<div class="act pad">
        <div class="act-top"><b>${esc(user)}</b><span>${all.length} profil${all.length > 1 ? "s" : ""} · ${tot.movies} film${tot.movies > 1 ? "s" : ""} · ${tot.eps} épisode${tot.eps > 1 ? "s" : ""} · ${fmtH(tot.hours)}</span></div>
        ${all.length > 1 ? `<div class="act-profs" id="actP">${all.map(({ p }) => `<button class="${p.id === sel.p.id ? "on" : ""}" data-p="${esc(p.id)}">${avatar(p)}<span>${esc(p.name)}</span></button>`).join("")}</div>` : ""}
        ${body}
        <p class="small muted act-note">Lecture seule : tu vois ce qui a été regardé, tu ne peux rien modifier. Le temps est estimé d'après la progression de lecture.</p></div>`;
    };
    draw();
    if (app._actH) app.removeEventListener("click", app._actH);
    app.addEventListener("click", app._actH = function h(e) {
      if (!document.body.contains($(".act"))) { app.removeEventListener("click", h); return; }
      const pb = e.target.closest("#actP [data-p]"); if (pb) { cur = pb.dataset.p; draw(); return; }
      const fb = e.target.closest("#actF [data-f]"); if (fb) { filt = fb.dataset.f; draw(); return; }
      const c = e.target.closest(".act-card"); if (!c) return;
      const [type, id, vid] = c.dataset.t.split("|"); const { s } = (profs.map((p) => ({ p, s: stats(p.id) })).find((x) => x.p.id === cur)) || {};
      const x = s && s.list.find((y) => y.videoId === vid); if (!x) return;
      const fr = fraction(x), done = fin(x);
      actionSheet(x.name || "Titre", [
        { label: "Regarder", icon: ICON.play, run: () => go(`#/title/${enc(type)}/${enc(id)}`) },
        { label: done ? "Vu en entier" : fr > 0 ? `Arrêté à ${Math.round(fr * 100)} %` : "Pas commencé", icon: ICON.check || ICON.play, run: () => {} },
      ]);
    });
  }

  // ------------------------------------------------------------------ pages légales et aide
  const LEGAL = {
    help: ["Aide · Comment ça marche", `
      <h3>Ton compte</h3><p>Crée un compte avec un identifiant et un mot de passe. Un nouveau compte doit être validé par l'administrateur avant de pouvoir regarder ; il peut te donner un accès d'essai ou un accès sans limite.</p>
      <h3>Les profils</h3><p>Chaque compte peut avoir jusqu'à 10 profils (avatar, profil enfant, code à 4 chiffres, Face ID). Le profil principal gère les autres : accès, période d'essai et temps d'écran par jour.</p>
      <h3>Regarder</h3><p>TVO affiche les catalogues et les fiches (en français grâce à TMDB). Les vidéos viennent des add-ons que tu ajoutes dans Réglages › Add-ons : TVO les teste et les classe par langue, qualité et vitesse.</p>
      <h3>La télé</h3><p>Sur la TV : Réglages › Connexion rapide, puis scanne le QR code avec ton téléphone connecté. Ta liste, ta progression et tes profils sont synchronisés.</p>
      <h3>Appui long</h3><p>Appuie longuement sur une carte pour ses options : reprendre, Ma liste, marquer comme vu, retirer…</p>`],
    terms: ["Conditions d'utilisation", `
      <p class="small muted">Dernière mise à jour : novembre 2026</p>
      <h3>1. Objet</h3><p>TVO est une application de lecture et d'organisation de contenus vidéo. Elle n'héberge, ne fournit et ne vend aucun film, série ou chaîne : elle affiche des informations publiques (TMDB) et lit les vidéos fournies par des services ou des add-ons que l'utilisateur choisit d'ajouter.</p>
      <h3>2. Accès</h3><p>L'utilisation nécessite un compte personnel. L'administrateur de l'application décide d'autoriser, de limiter dans le temps (essai), de suspendre ou de supprimer un compte, sans obligation de motif. Un compte est strictement personnel : son partage est interdit.</p>
      <h3>3. Responsabilité de l'utilisateur</h3><p>L'utilisateur est seul responsable des add-ons, listes et sources qu'il ajoute, et s'engage à n'accéder qu'à des contenus qu'il a le droit de regarder, dans le respect du droit d'auteur et des lois en vigueur. Tout usage illicite est interdit et peut entraîner la suppression du compte.</p>
      <h3>4. Sécurité</h3><p>Le mot de passe doit rester secret. Les tentatives d'accès frauduleuses sont bloquées automatiquement. En cas de doute, utilise « Déconnecter tous mes appareils ».</p>
      <h3>5. Disponibilité</h3><p>L'application est fournie en l'état, sans garantie de disponibilité continue. Les fonctionnalités peuvent évoluer par mises à jour automatiques.</p>
      <h3>6. Fin d'utilisation</h3><p>Tu peux supprimer ton compte à tout moment dans Réglages › Compte. Ces conditions sont régies par le droit français.</p>`],
    privacy: ["Politique de confidentialité", `
      <p class="small muted">Dernière mise à jour : novembre 2026</p>
      <h3>Données enregistrées</h3><p>Ton identifiant ; ton mot de passe sous forme chiffrée (bcrypt, jamais en clair) ; tes profils, ta liste, ta progression de lecture, tes add-ons et réglages, pour les synchroniser entre tes appareils (l'administrateur de TVO peut consulter, en lecture seule, ce qui a été regardé : titres, avancement et temps estimé) ; la date d'inscription et de dernière activité ; le statut et la durée d'accès de ton compte.</p>
      <h3>Données non collectées</h3><p>Pas d'adresse e-mail obligatoire, pas de nom, pas de géolocalisation, pas de publicité, pas de revente ni de partage de données à des tiers.</p>
      <h3>Hébergement</h3><p>Les données sont hébergées chez Supabase (serveurs en Europe) et ne sont accessibles qu'à travers des fonctions contrôlées. Les échanges sont chiffrés (HTTPS).</p>
      <h3>Services tiers</h3><p>Les informations des films viennent de TMDB, les bandes-annonces de YouTube, les mises à jour de GitHub. Ces services reçoivent les requêtes techniques nécessaires (adresse IP), selon leurs propres politiques. La vérification des mots de passe ayant fuité n'envoie qu'un fragment anonyme de son empreinte.</p>
      <h3>Durée</h3><p>Les données sont conservées tant que le compte existe et effacées à sa suppression.</p>
      <h3>Tes droits (RGPD)</h3><p>Tu peux consulter, corriger ou supprimer tes données à tout moment : Réglages › Compte › Supprimer mon compte efface définitivement ton compte et tes données. Pour toute demande, contacte l'administrateur de l'application.</p>`],
    about: ["À propos", `<p><b>TVO</b> — films, séries et TV en direct sur téléphone, iPhone et télévision.</p><p>Version ${esc(VERSION.name)}</p>
      <p>Données des films et séries : <b>TMDB</b>. Ce produit utilise l'API TMDB mais n'est ni approuvé ni certifié par TMDB.</p>
      <p>Guide des programmes TV : XML TV Fr. Logos de chaînes : tv-logos. Listes de chaînes gratuites : iptv-org, Free-TV.</p>
      <p>TVO n'héberge aucun contenu vidéo.</p>`],
  };
  function screenLegal(k) {
    setTabs(null);
    const [t, html] = LEGAL[k] || LEGAL.about;
    app.innerHTML = header(t, `<button class="icon-btn" onclick="history.back()" aria-label="Retour">${ICON.back}</button>`) + `<article class="legal pad">${html}</article>`;
  }
  // ------------------------------------------------------------------ compte Google / Apple (Supabase Auth)
  const AUTH_BASE = "https://vfxblubjsxwseacmslnu.supabase.co/auth/v1";
  const REDIRECT = "tvo://auth";
  const account = () => LS.get("auth", null);
  function signIn(provider) {
    location.href = `${AUTH_BASE}/authorize?provider=${provider}&redirect_to=${encodeURIComponent(REDIRECT)}`;
  }
  /** Fournisseurs réellement activés côté serveur (les autres boutons sont masqués). */
  let AUTH_PROVIDERS = LS.get("authprov", { google: false, apple: false, email: true });
  fetch(`${AUTH_BASE}/settings`, { headers: { apikey: SB.key } }).then((r) => r.json()).then((d) => {
    const e = d.external || {}; AUTH_PROVIDERS = { google: !!e.google, apple: !!e.apple, email: !!e.email }; LS.set("authprov", AUTH_PROVIDERS);
  }).catch(() => {});
  async function signInEmail(email) {
    const r = await fetch(`${AUTH_BASE}/otp?redirect_to=${encodeURIComponent(REDIRECT)}`, { method: "POST", headers: { apikey: SB.key, "Content-Type": "application/json" },
      body: JSON.stringify({ email, create_user: true }) });
    if (!r.ok) throw new Error(r.status === 429 ? "Trop de demandes, réessaie dans quelques minutes." : "Envoi impossible.");
  }
  // ------------------------------------------------------------------ compte TVO (identifiant + mot de passe, géré par TVO)
  const acct = () => LS.get("acct", null);
  const cleanUser = (u) => String(u || "").trim().toLowerCase();
  /** Mêmes règles que le serveur (le serveur revérifie de toute façon). */
  function passProblem(user, p) {
    const l = String(p || "").toLowerCase();
    if (l.length < 10) return "Mot de passe : 10 caractères minimum";
    if (!/[a-zà-ÿ]/i.test(p) || !/[0-9]/.test(p)) return "Mot de passe : mélange des lettres et des chiffres";
    if (user && l.includes(String(user).toLowerCase())) return "Le mot de passe ne doit pas contenir ton identifiant";
    if (/^(.)\1+$/.test(l) || /(0123|1234|2345|3456|4567|5678|6789|azert|qwert|abcd|motdepasse|password|soleil|bonjour|doudou|loulou|chouchou|marseille|football|tvo)/.test(l)) return "Mot de passe trop facile à deviner";
    return null;
  }
  function passScore(p) {
    p = String(p || ""); let s = 0;
    if (p.length >= 10) s++; if (p.length >= 14) s++;
    if (/[a-z]/.test(p) && /[A-Z]/.test(p)) s++; if (/[0-9]/.test(p)) s++; if (/[^A-Za-z0-9]/.test(p)) s++;
    return Math.min(4, s);
  }
  /** Vérifie si le mot de passe figure dans une fuite connue (Have I Been Pwned) :
   *  seuls les 5 premiers caractères de son empreinte partent sur Internet, jamais le mot de passe. */
  async function passLeaked(p) {
    try {
      const b = await crypto.subtle.digest("SHA-1", new TextEncoder().encode(p));
      const h = [...new Uint8Array(b)].map((x) => x.toString(16).padStart(2, "0")).join("").toUpperCase();
      const t = await (await fetch("https://api.pwnedpasswords.com/range/" + h.slice(0, 5), { headers: { "Add-Padding": "true" } })).text();
      return t.split("\n").some((line) => { const [suf, n] = line.trim().split(":"); return suf === h.slice(5) && Number(n) > 0; });
    } catch { return false; }
  }
  async function checkNewPass(user, pass) {
    const pb = passProblem(user, pass); if (pb) throw new Error(pb);
    if (await passLeaked(pass)) throw new Error("Ce mot de passe a déjà fuité sur Internet : choisis-en un autre");
  }
  /** Efface du téléphone les données propres à un compte (profils, listes, progression, add-ons)
   *  pour qu'un autre compte ne récupère jamais les profils du précédent. Les réglages de l'appareil restent. */
  function wipeAccountData() {
    try {
      Object.keys(localStorage).forEach((k) => { if (/^tvo\.(lib|libdel|prog)\./.test(k)) localStorage.removeItem(k); });
      ["profiles", "profdel", "porder", "porder_t", "addons", "addons_t", "shared_addons", "share_urls", "home", "qpref", "badsrc", "last_profile", "profile"].forEach((k) => LS.del(k));
    } catch { /* */ }
    S.profiles = []; S.profile = null; S.addons = [CINEMETA]; try { cache.clear(); metaCache.clear(); } catch { /* */ }
  }
  async function acctRegister(user, pass, email) {
    user = cleanUser(user);
    if (!/^[a-z0-9._-]{3,24}$/.test(user)) throw new Error("Identifiant : 3 à 24 caractères (lettres, chiffres, . _ -)");
    await checkNewPass(user, pass);
    // Déjà connecté à un compte sur ce téléphone : le nouveau compte part de zéro (nouvel espace, aucun profil repris)
    if (acct()) { await syncNow().catch(() => {}); LS.del("sync_id"); wipeAccountData(); }
    else await syncNow();
    const id = await rpc("tvo_register", { p_user: user, p_pass: pass, p_id: syncId(), p_email: email || null });
    if (id && id !== syncId()) LS.set("sync_id", id);
    await acctLogin(user, pass);
  }
  async function acctLogin(user, pass) {
    user = cleanUser(user);
    const r = await rpc("tvo_auth", { p_user: user, p_pass: pass });
    if (!r) throw new Error("Identifiant ou mot de passe incorrect");
    const prev = LS.get("sync_id", null);
    if (prev && r.sync_id && prev !== r.sync_id && (acct() || LS.get("was_acct", false))) { await syncNow().catch(() => {}); wipeAccountData(); } // autre compte : on ne mélange pas les profils
    LS.set("sync_id", r.sync_id); LS.set("was_acct", true);
    LS.set("acct", { user: r.user, token: r.token, role: r.role, status: r.status, expires_at: r.expires_at, checked: Date.now() });
    await syncNow();
  }
  /** Vérifie le statut du compte auprès du serveur (à l'ouverture, puis régulièrement). */
  async function acctRefresh() {
    const a = acct(); if (!a) return a;
    if (a.device) { // télé reliée par code : statut du compte relié à cette synchronisation
      try { const r = await rpc("tvo_device_status", { p_id: syncId() }); const st = r && r.status;
        if (!st || st === "signed_out") { LS.set("acct", null); return null; }
        const n = { ...a, status: st, checked: Date.now() }; LS.set("acct", n); return n; } catch { return a; }
    }
    if (!a.token) return a;
    try {
      const r = await rpc("tvo_me", { p_token: a.token });
      if (!r || r.status === "signed_out") { LS.set("acct", null); return null; }
      if (r.sync_id && r.sync_id !== syncId()) LS.set("sync_id", r.sync_id);
      const n = { ...a, role: r.role, status: r.status, expires_at: r.expires_at, checked: Date.now() }; LS.set("acct", n); return n;
    } catch { return a; } // hors connexion : on garde le dernier statut connu
  }
  const acctOk = () => { const a = acct(); return !!(a && (a.token || a.device) && a.status === "active" && Date.now() - (a.checked || 0) < 14 * 864e5); };
  const isAccountAdmin = () => { const a = acct(); return !!(a && a.role === "admin" && a.status === "active"); };
  function acctLogout() {
    const a = acct(); if (a && a.token) rpc("tvo_logout", { p_token: a.token }).catch(() => {});
    LS.set("acct", null); LS.set("auth", null); LS.del("sync_id"); wipeAccountData();
    toast("Déconnecté. Les profils de ce compte ont été retirés de ce téléphone.");
  }
  function signOut() { LS.set("auth", null); toast("Déconnecté. Tes données restent sur ce téléphone."); }
  async function authToken() {
    const a = account(); if (!a) return null;
    if (Date.now() < a.exp - 60000) return a.access;
    try {
      const r = await fetch(`${AUTH_BASE}/token?grant_type=refresh_token`, { method: "POST", headers: { apikey: SB.key, "Content-Type": "application/json" }, body: JSON.stringify({ refresh_token: a.refresh }) });
      if (!r.ok) throw 0;
      const d = await r.json();
      LS.set("auth", { ...a, access: d.access_token, refresh: d.refresh_token, exp: Date.now() + d.expires_in * 1000 });
      return d.access_token;
    } catch { return null; }
  }
  /** Relie ce compte à l'espace de synchro : le même sur tous les appareils connectés au compte. */
  async function linkAccount() {
    const t = await authToken(); if (!t) return;
    const id = await rpc("tvo_account_link", { p_id: syncId() }, t);
    if (id && id !== syncId()) LS.set("sync_id", id);
    await syncNow();
  }
  async function approveTv(code, key) {
    code = String(code || "").replace(/\D/g, "");
    if (code.length !== 6) { toast("Code à 6 chiffres attendu."); return false; }
    await syncNow();
    let ok = false, err = "";
    try { ok = await rpc("tvo_login_approve", { p_code: code, p_id: syncId(), p_key: key || null }); } catch (e) { err = String(e.message || ""); }
    toast(ok ? "TV connectée ✓" : /429|essais|P0001|400/.test(err) ? "Trop d'essais. Réessaie dans 10 minutes." : "Code invalide ou expiré."); return !!ok;
  }
  async function handleUrl(url) {
    if (!url || !url.startsWith("tvo://")) return;
    const u = new URL(url.replace("tvo://", "https://tvo.app/"));
    const q = new URLSearchParams((u.hash || "").slice(1) + "&" + u.search.slice(1));
    if (u.pathname === "/auth") {
      if (!q.get("access_token")) { toast(q.get("error_description") || "Connexion annulée."); return; }
      let email = "";
      try { email = (await (await fetch(`${AUTH_BASE}/user`, { headers: { apikey: SB.key, Authorization: "Bearer " + q.get("access_token") } })).json()).email || ""; } catch {}
      LS.set("auth", { access: q.get("access_token"), refresh: q.get("refresh_token"), exp: Date.now() + Number(q.get("expires_in") || 3600) * 1000, email });
      try { await linkAccount(); toast("Connecté ✓ Tes appareils sont synchronisés."); } catch { toast("Connecté, synchro à réessayer."); }
      if (curHash().startsWith("#/settings")) route();
    } else if (u.pathname === "/login" && q.get("code")) {
      const k = q.get("k");
      if (!/^[0-9a-f]{64}$/.test(k || "")) { toast("QR code non reconnu."); return; }
      if (confirm("Connecter ce téléviseur à ton compte TVO ?\n\nNe confirme que si ce QR code s'affiche sur TA télévision.")) approveTv(q.get("code"), k);
    }
  }
  if (window.TVO_DESKTOP) { document.documentElement.classList.add("desktop", "mac"); window.TVO_DESKTOP.onDeepLink((u) => handleUrl(u)); }
  try {
    const App = window.Capacitor && Capacitor.Plugins && Capacitor.Plugins.App;
    if (App) { App.addListener("appUrlOpen", (e) => handleUrl(e.url)); App.getLaunchUrl().then((r) => r && handleUrl(r.url)).catch(() => {}); }
  } catch {}

  function exportDoc() {
    const profiles = {};
    S.profiles.forEach((p) => (profiles[p.id] = { id: p.id, name: p.name, color: p.color, t: p.t || 0, ...(p.off && p.off.length ? { off: p.off } : {}), ...(p.admin ? { admin: true } : {}), ...(p.kids ? { kids: true } : {}), ...(p.pin ? { pin: p.pin } : {}), ...(p.icon ? { icon: p.icon } : {}), ...(p.disabled ? { disabled: true } : {}), ...(p.trialUntil ? { trialUntil: p.trialUntil, trialDays: p.trialDays || null } : {}), ...(p.limit ? { limit: p.limit } : {}) }));
    Object.entries(LS.get("profdel", {})).forEach(([id, t]) => { if (!profiles[id]) profiles[id] = { id, name: "", color: "#8B5CF6", t, del: true }; });
    const lib = {}, prog = {};
    S.profiles.forEach((p) => {
      const m = {};
      LS.get("lib." + p.id, []).forEach((it) => (m[it.id] = { item: it, t: it.addedAt || 0 }));
      Object.entries(LS.get("libdel." + p.id, {})).forEach(([id, t]) => { if (!m[id] || m[id].t < t) m[id] = { item: (m[id] && m[id].item) || { id, type: "movie", name: "" }, t, del: true }; });
      lib[p.id] = m;
      const pm = {}; LS.get("prog." + p.id, []).forEach((x) => (pm[x.videoId] = x)); prog[p.id] = pm;
    });
    return { v: 1, profiles, addons: S.addons, addonsT: LS.get("addons_t", 0), lib, prog, tmdbKey: LS.get("tmdb_key", null), tmdbT: LS.get("tmdb_t", 0), home: homeLayout(), bad: badMap(), qpref: LS.get("qpref", { v: "all", t: 0 }), porder: LS.get("porder", null), porderT: LS.get("porder_t", 0), fanartKey: fanartKey(), fanartT: LS.get("fanart_t", 0) };
  }
  function mergeDocs(a, b) {
    const mm = (x = {}, y = {}, t) => { const o = { ...x }; Object.entries(y).forEach(([k, v]) => { if (!o[k] || t(v) > t(o[k])) o[k] = v; }); return o; };
    const profiles = mm(a.profiles, b.profiles, (p) => p.t || 0);
    const pids = new Set([...Object.keys(a.lib || {}), ...Object.keys(b.lib || {}), ...Object.keys(a.prog || {}), ...Object.keys(b.prog || {})]);
    const lib = {}, prog = {};
    pids.forEach((pid) => {
      if (profiles[pid] && profiles[pid].del) return;
      lib[pid] = mm((a.lib || {})[pid], (b.lib || {})[pid], (l) => l.t || 0);
      const pm = mm((a.prog || {})[pid], (b.prog || {})[pid], (p) => p.updatedAt || 0);
      prog[pid] = Object.fromEntries(Object.values(pm).sort((x, y) => y.updatedAt - x.updatedAt).slice(0, 400).map((p) => [p.videoId, p]));
    });
    const useB = (b.addonsT || 0) > (a.addonsT || 0) && b.addons && b.addons.length;
    const tB = (b.tmdbT || 0) > (a.tmdbT || 0);
    return { v: 1, profiles, addons: useB ? b.addons : a.addons, addonsT: useB ? b.addonsT : (a.addonsT || 0), lib, prog,
      tmdbKey: tB ? b.tmdbKey || null : a.tmdbKey || null, tmdbT: tB ? b.tmdbT : (a.tmdbT || 0),
      fanartKey: (b.fanartT || 0) > (a.fanartT || 0) ? b.fanartKey || null : a.fanartKey || null, fanartT: Math.max(a.fanartT || 0, b.fanartT || 0),
      home: ((b.home && b.home.t) || 0) > ((a.home && a.home.t) || 0) ? b.home : (a.home || null),
      bad: mm(a.bad, b.bad, (t) => t || 0),
      qpref: ((b.qpref && b.qpref.t) || 0) > ((a.qpref && a.qpref.t) || 0) ? b.qpref : (a.qpref || { v: "all", t: 0 }),
      porder: (b.porderT || 0) > (a.porderT || 0) ? b.porder : a.porder, porderT: Math.max(a.porderT || 0, b.porderT || 0) };
  }
  function importDoc(d) {
    // Ordre des profils choisi par l'admin sur un autre appareil : s'il est plus récent, on le reprend
    const newOrder = Array.isArray(d.porder) && (d.porderT || 0) > LS.get("porder_t", 0);
    if (newOrder) { LS.set("porder", d.porder); LS.set("porder_t", d.porderT); }
    const order = newOrder ? d.porder : S.profiles.map((p) => p.id);
    S.profiles = Object.values(d.profiles || {}).filter((p) => !p.del)
      .sort((x, y) => ((order.indexOf(x.id) + 1 || 1e9) - (order.indexOf(y.id) + 1 || 1e9)))
      .map((p) => { const { del, ...rest } = p; return { ...rest, t: p.t || 0 }; });
    LS.set("profiles", S.profiles);
    if (S.profile) { const cur = S.profiles.find((x) => x.id === S.profile.id); if (cur) S.profile = cur; }
    LS.set("profdel", Object.fromEntries(Object.values(d.profiles || {}).filter((p) => p.del).map((p) => [p.id, p.t])));
    S.profiles.forEach((p) => {
      const l = Object.values((d.lib || {})[p.id] || {});
      LS.set("lib." + p.id, l.filter((x) => !x.del).map((x) => x.item).sort((x, y) => (y.addedAt || 0) - (x.addedAt || 0)));
      LS.set("libdel." + p.id, Object.fromEntries(l.filter((x) => x.del).map((x) => [x.item.id, x.t])));
      LS.set("prog." + p.id, Object.values((d.prog || {})[p.id] || {}).sort((x, y) => y.updatedAt - x.updatedAt).slice(0, 400));
    });
    if (d.home && (d.home.t || 0) > homeLayout().t) LS.set("home", d.home);
    if (d.bad) { const now = Date.now(), m = {}; Object.entries(d.bad).forEach(([k, t]) => { if (now - t <= BAD_TTL) m[k] = t; }); LS.set("badsrc", m); }
    if (d.qpref && (d.qpref.t || 0) > (LS.get("qpref", { t: 0 }).t || 0)) LS.set("qpref", d.qpref);
    if ((d.fanartT || 0) > LS.get("fanart_t", 0)) { LS.set("fanart_key", d.fanartKey || null); LS.set("fanart_t", d.fanartT); FANART_CACHE.clear(); }
    if ((d.tmdbT || 0) > LS.get("tmdb_t", 0) || (d.tmdbKey && !tmdbKey())) { LS.set("tmdb_key", d.tmdbKey || null); LS.set("tmdb_t", d.tmdbT); cache.clear(); metaCache.clear(); }
    if ((d.addonsT || 0) > LS.get("addons_t", 0) && d.addons && d.addons.length) { S.addons = cleanAddons(d.addons); LS.set("addons", S.addons); LS.set("addons_t", d.addonsT); cache.clear(); }
    if (S.profile) { const p = S.profiles.find((x) => x.id === S.profile.id); if (p) selectProfile(p); else S.profile = null; }
  }
  async function syncNow() {
    if (syncState.busy) return syncState.busy;
    syncState.busy = (async () => {
      try {
        const id = syncId();
        const before = JSON.stringify(exportDoc());
        const remote = (await rpc("tvo_pull", { p_id: id })) || {};
        const merged = mergeDocs(exportDoc(), remote);
        importDoc(merged);
        await rpc("tvo_push", { p_id: id, p_doc: merged });
        syncState.status = "Synchronisé à " + new Date().toLocaleTimeString("fr-FR", { hour: "2-digit", minute: "2-digit" });
        return JSON.stringify(exportDoc()) !== before;
      } catch { syncState.status = "Synchronisation impossible (pas de connexion ?)"; return false; }
      finally { syncState.busy = null; }
    })();
    return syncState.busy;
  }
  async function pairCreate() { await syncNow(); return rpc("tvo_pair_create", { p_id: syncId() }); }
  async function pairClaim(code) {
    const id = await rpc("tvo_pair_claim", { p_code: code });
    if (!id) return false;
    LS.set("sync_id", id); await syncNow(); return true;
  }

  // ------------------------------------------------------------------ UI helpers
  const app = $("#app");
  const tabs = $("#tabs");
  function toast(msg, ms = 2600) {
    const t = $("#toast"); t.textContent = msg; t.hidden = false;
    clearTimeout(toast._t); toast._t = setTimeout(() => (t.hidden = true), ms);
  }
  const go = (hash) => setHash(hash);
  const AVATAR_ICONS = ["", "🦊", "🐼", "🐯", "🦁", "🐸", "🐙", "🦄", "🐶", "🐱", "🚀", "⭐", "🎮", "⚽", "🎧", "🍿"];
  const avatar = (p, cls = "") => `<div class="avatar ${cls} ${p.icon ? "emoji" : ""}" style="background:linear-gradient(135deg, ${p.color}, ${p.color}99)">${p.icon ? esc(p.icon) : esc((p.name || "?").slice(0, 1).toUpperCase())}</div>`;
  async function pinHash(pin) {
    try { const b = await crypto.subtle.digest("SHA-256", new TextEncoder().encode("tvo-pin:" + pin)); return [...new Uint8Array(b)].map((x) => x.toString(16).padStart(2, "0")).join(""); }
    catch { let h = 0; for (const ch of "tvo-pin:" + pin) h = (h * 31 + ch.charCodeAt(0)) | 0; return "j" + (h >>> 0).toString(16); }
  }
  const BIO = () => window.Capacitor && Capacitor.Plugins && Capacitor.Plugins.NativeBiometric;
  async function bioAvailable() { try { const b = BIO(); if (!b) return null; const r = await b.isAvailable({ useFallback: false }); return r && r.isAvailable ? r : null; } catch { return null; } }
  const bioName = (r) => (r && (r.biometryType === 2 || r.biometryType === 4) ? "Face ID" : r && r.biometryType === 1 ? "Touch ID" : "l'empreinte");
  /** Déverrouille un profil protégé : Face ID / Touch ID si activé, sinon code. Renvoie true si c'est bon. */
  function unlockProfile(p, title) {
    return new Promise(async (done) => {
      const bio = await bioAvailable();
      const box = document.createElement("div"); box.className = "pin-sheet";
      box.innerHTML = `<div class="pin-card"><div class="pin-av">${avatar(p)}</div><b>${esc(title || p.name)}</b><span class="pin-msg" id="pinMsg">Saisis le code à 4 chiffres</span>
        <div class="pin-dots"><i></i><i></i><i></i><i></i></div>
        <div class="pin-pad">${[1, 2, 3, 4, 5, 6, 7, 8, 9].map((k) => `<button data-k="${k}">${k}</button>`).join("")}
          ${bio ? `<button class="pin-bio" data-bio aria-label="${bioName(bio)}">${bioName(bio) === "Face ID" ? "🙂" : "☝️"}</button>` : `<button disabled></button>`}<button data-k="0">0</button><button data-k="del" aria-label="Effacer">⌫</button></div>
        ${bio ? `<button class="btn block" data-bio>Utiliser ${bioName(bio)}</button>` : ""}<button class="btn block ghost" data-x>Annuler</button></div>`;
      document.body.appendChild(box);
      let v = "", busy = false;
      const msg = box.querySelector("#pinMsg"), dots = box.querySelectorAll(".pin-dots i");
      const paint = (err) => { dots.forEach((d, i) => { d.classList.toggle("on", i < v.length); d.classList.toggle("err", !!err); }); };
      const close = (r) => { document.removeEventListener("keydown", onKey); box.remove(); done(r); };
      const tryBio = async () => {
        if (!bio || busy) return; busy = true;
        try { await BIO().verifyIdentity({ reason: `Déverrouiller le profil ${p.name}`, title: `Profil ${p.name}`, subtitle: "TVO", negativeButtonText: "Code" }); busy = false; return close(true); }
        catch { busy = false; msg.textContent = "Saisis le code à 4 chiffres"; }
      };
      const press = async (k) => {
        if (busy) return;
        if (k === "del") v = v.slice(0, -1); else if (v.length < 4) v += k;
        paint(false); if (navigator.vibrate) navigator.vibrate(6);
        if (v.length === 4) {
          busy = true; const ok = (await pinHash(v)) === p.pin; busy = false;
          if (ok) return close(true);
          v = ""; paint(true); msg.textContent = "Code incorrect, réessaie"; msg.classList.add("err"); if (navigator.vibrate) navigator.vibrate([40, 40, 40]);
          setTimeout(() => { paint(false); msg.classList.remove("err"); }, 900);
        }
      };
      const onKey = (e) => { if (/^[0-9]$/.test(e.key)) press(e.key); else if (e.key === "Backspace") press("del"); else if (e.key === "Escape") close(false); };
      document.addEventListener("keydown", onKey);
      box.addEventListener("pointerdown", (e) => {
        if (e.target === box || e.target.closest("[data-x]")) return close(false);
        if (e.target.closest("[data-bio]")) return tryBio();
        const b = e.target.closest("[data-k]"); if (b) { e.preventDefault(); press(b.dataset.k); }
      });
      // Face ID se lance tout seul si l'utilisateur l'a activé pour ce profil sur cet appareil
      if (bio && LS.get("bio." + p.id, false)) setTimeout(tryBio, 250);
    });
  }
  async function offerBio(p) {
    const bio = await bioAvailable(); if (!bio || LS.get("bio." + p.id, null) !== null) return;
    if (confirm(`Utiliser ${bioName(bio)} pour déverrouiller le profil ${p.name} sur cet appareil ?`)) { LS.set("bio." + p.id, true); toast(`${bioName(bio)} activé ✓`); }
    else LS.set("bio." + p.id, false);
  }
  /** Code PIN à 4 chiffres : fenêtre de saisie ; renvoie le code ou null. */
  function askPin(title) {
    return new Promise((done) => {
      const box = document.createElement("div"); box.className = "pin-sheet";
      box.innerHTML = `<div class="pin-card"><b>${esc(title)}</b><div class="pin-dots"><i></i><i></i><i></i><i></i></div>
        <div class="pin-pad">${[1, 2, 3, 4, 5, 6, 7, 8, 9, "", 0, "⌫"].map((k) => `<button ${k === "" ? "disabled" : ""} data-k="${k}">${k}</button>`).join("")}</div>
        <button class="btn block" data-x>Annuler</button></div>`;
      document.body.appendChild(box); let v = "";
      const dots = () => box.querySelectorAll(".pin-dots i").forEach((d, i) => d.classList.toggle("on", i < v.length));
      const close = (r) => { box.remove(); done(r); };
      box.addEventListener("pointerdown", (e) => {
        if (e.target === box || e.target.closest("[data-x]")) return close(null);
        const k = e.target.closest("[data-k]"); if (!k) return; e.preventDefault();
        if (k.dataset.k === "⌫") v = v.slice(0, -1); else if (v.length < 4) v += k.dataset.k;
        dots(); if (v.length === 4) setTimeout(() => close(v), 120);
      });
    });
  }
  const posterHTML = (m) => `<button class="poster" data-open="${esc(m.type)}|${esc(m.id)}" aria-label="${esc(m.name)}">
      <span class="fallback">${esc(m.name)}</span>${m.poster ? `<img src="${esc(m.poster)}" alt="" loading="lazy" decoding="async" onerror="tvoImgFb(this)">` : ""}</button>`;
  const landHTML = (m) => `<button class="land ${m.type === "tv" || m.type === "channel" ? "channel" : ""}" data-open="${esc(m.type)}|${esc(m.id)}" aria-label="${esc(m.name)}">
      ${m.background || m.poster ? `<img src="${esc(m.type === "tv" || m.type === "channel" ? m.poster : m.background || m.poster)}" alt="" loading="lazy" decoding="async" onerror="this.remove()">` : ""}
      <span class="cap"><b>${esc(m.name)}</b><span>${[m.releaseInfo, typeLabel(m.type, false), m.imdbRating ? "★ " + m.imdbRating : ""].filter(Boolean).map(esc).join(" · ")}</span></span></button>`;
  // ---- Photos d'acteurs et de réalisateurs : cadrées sur le visage, avec une silhouette tant qu'il n'y a pas de photo (absente, en route ou cassée)
  const FACE_SVG = `<svg class="ph-no" viewBox="0 0 48 48" fill="currentColor" aria-hidden="true"><circle cx="24" cy="18.5" r="8.5"/><path d="M24 30c-9.4 0-16 5.4-16 13v5h32v-5c0-7.6-6.6-13-16-13z"/></svg>`;
  /** Cadrage automatique sur le visage fourni par TMDB ; en cas d'échec, la photo simple, puis la silhouette. */
  const faceUrl = (u) => String(u).replace(/\/t\/p\/w\d+\//, "/t/p/w180_and_h180_face/");
  window.tvoFaceFb = (img) => { const u = img.dataset.p; if (u) { img.dataset.p = ""; img.src = u; } else img.remove(); };
  const faceHTML = (photo) => `<span class="ph">${FACE_SVG}${photo ? `<img src="${esc(faceUrl(photo))}" data-p="${esc(photo)}" alt="" loading="lazy" decoding="async" onerror="tvoFaceFb(this)">` : ""}</span>`;
  const portraitHTML = (m) => {
    const tv = m.type === "tv" || m.type === "channel";
    return `<button class="pcard" data-open="${esc(m.type)}|${esc(m.id)}" aria-label="${esc(m.name)}">
      <span class="pimg ${tv ? "channel" : ""}">${m.poster || m.background ? `<img src="${esc(m.poster || m.background)}" alt="" loading="lazy" decoding="async" onerror="tvoImgFb(this)">` : `<span class="pfall">${esc(m.name)}</span>`}
        ${m.imdbRating ? `<span class="rate">★ ${esc(m.imdbRating)}</span>` : tv ? '<span class="rate live">● En direct</span>' : ""}${m.type === "movie" && seenMovie(m.id) ? '<span class="seen">✓ Vu</span>' : ""}</span>
      <span class="pname">${esc(m.name)}</span></button>`;
  };
  const landCard = (m) => `<button class="lcard" data-open="${esc(m.type)}|${esc(m.id)}" aria-label="${esc(m.name)}">
      <span class="limg">${m.background || m.poster ? `<img src="${esc(m.background || m.poster)}" alt="" loading="lazy" decoding="async" onerror="this.remove()">` : ""}${m.imdbRating ? `<span class="rate">★ ${esc(m.imdbRating)}</span>` : ""}</span>
      <span class="pname">${esc(m.name)}</span></button>`;
  /** Titres longs : taille réduite (classe) au lieu d'une coupure « … ». */
  const longCls = (n) => { const l = String(n || "").length; return l > 40 ? " t-xlong" : l > 22 ? " t-long" : ""; };
  const isDesk = () => matchMedia("(min-width: 1024px)").matches;
  /** Ordinateur et TV : grandes images horizontales, qui s'agrandissent au survol (titre, année, note). */
  const netCard = (m) => (m.type === "tv" || m.type === "channel") ? landCard(m) : `<button class="ncard" data-open="${esc(m.type)}|${esc(m.id)}" aria-label="${esc(m.name)}">
      <span class="nimg">${m.background || m.poster ? `<img src="${esc(m.background || m.poster)}" alt="" loading="lazy" decoding="async" onerror="this.remove()">` : ""}</span>
      <span class="nshade"></span><span class="ninfo"><b>${esc(m.name)}</b><span>${[m.releaseInfo, m.imdbRating ? "★ " + m.imdbRating : "", (m.genres || []).slice(0, 2).map(genreLabel).join(" · ")].filter(Boolean).map(esc).join("  ·  ")}</span></span></button>`;
  const KIDS_EMO = [[/tout-petits/i, "🧸"], [/disney/i, "🏰"], [/netflix|prime/i, "🍿"], [/animation|dessins/i, "🎨"], [/aventure/i, "🧭"], [/com[eé]die|rire/i, "😄"], [/nouve/i, "🎬"], [/music/i, "🎵"], [/mieux not/i, "⭐"], [/s[eé]ries/i, "📺"], [/enfants|famille/i, "🌈"]];
  /** Titre de rangée : pastille de couleur nette à la place des émojis de statut (🟢 🟠 🔴…), sinon l'icône habituelle. */
  const ST_DOTS = { "🟢": "#34c759", "🟠": "#ff9f0a", "🔴": "#ff453a", "🟡": "#ffd60a", "🔵": "#0a84ff", "🟣": "#bf5af2", "⚪": "#e5e5ea" };
  const stTitle = (t) => { const s = String(t || "").trim(); const k = Object.keys(ST_DOTS).find((e) => s.startsWith(e));
    return k ? `<span class="sdot" style="--c:${ST_DOTS[k]}"></span>${esc(s.slice(k.length).trim())}` : `${rowIcon(s)}${esc(s)}`; };
  const rowIcon = (title) => (document.querySelector(".kidspage") && (KIDS_EMO.find(([r]) => r.test(title)) || [])[1]) ? `<span class="kemo">${KIDS_EMO.find(([r]) => r.test(title))[1]}</span>` : /top 10/i.test(title) ? ICON.trophy : /halloween/i.test(title) ? ICON.ghost : /no[eë]l|nouvel an|p[aâ]ques|valentin|vacances/i.test(title) ? ICON.gift
    : /saga|collection/i.test(title) ? ICON.layers : /cat[eé]gor/i.test(title) ? ICON.grid : /mini/i.test(title) ? ICON.list
    : /s[eé]ries?/i.test(title) ? ICON.series : /tendance|populaire|nouveaut/i.test(title) ? ICON.trend : /^(Nouv|Dernier|Actuellement|Bient)/.test(title) ? ICON.star
    : /chaîne|sport|jeunesse/i.test(title) ? ICON.live : ICON.movie;
  /** Affiche en haute définition pour les grands en-têtes : TMDB w780 (et l'original pour les écrans très denses), Metahub « large ». */
  const hiPoster = (u) => String(u || "").replace(/(image\.tmdb\.org\/t\/p\/)w\d+\//, "$1w780/").replace(/\/poster\/(small|medium)\//, "/poster/large/");
  const hiSrcset = (u) => { const h = hiPoster(u); return /image\.tmdb\.org\/t\/p\/w780\//.test(h) ? `${h} 780w, ${h.replace("/w780/", "/original/")} 2000w` : ""; };
  const header = (title, extra = "", ico = "") => `<header class="header">${title ? `<h1>${ico ? `<span class="hico">${ico}</span>` : ""}${esc(title)}</h1>` : LOGO + '<span class="spacer"></span>'}${extra}</header>`;
  const metaLine = (m) => `<div class="meta-line"><span class="badge">${typeLabel(m.type, false)}</span>
      ${m.releaseInfo ? `<span>${esc(m.releaseInfo)}</span>` : ""}
      ${m.imdbRating ? `<span><span class="star">★</span> ${esc(m.imdbRating)}</span>` : ""}
      ${m.runtime ? `<span>${esc(m.runtime)}</span>` : ""}
      ${m.genres && m.genres.length ? `<span>${m.genres.slice(0, 3).map(genreLabel).map(esc).join(" · ")}</span>` : ""}</div>`;

  // Délégation : ouvrir une fiche
  document.addEventListener("click", (e) => {
    const el = e.target.closest("[data-open]");
    if (el) { const [type, id] = el.dataset.open.split("|"); go(`#/title/${enc(type)}/${enc(id)}`); }
  });
  // Ombre sous l'en-tête au défilement
  window.addEventListener("scroll", () => { const h = $(".header"); if (h) h.classList.toggle("scrolled", window.scrollY > 4); document.body.classList.toggle("scrolled-bg", window.scrollY > 4); }, { passive: true });

  // Icônes du menu : une seule famille au trait (elles se remplissent quand l'onglet est ouvert)
  const tabIco = (d) => `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${d}</svg>`;
  const TAB_ICO = {
    home: tabIco('<path d="M4 10.5 12 4l8 6.5V19a1 1 0 0 1-1 1h-4.5v-5.5h-5V20H5a1 1 0 0 1-1-1z"/>'),
    movies: tabIco('<rect x="3" y="5" width="18" height="14" rx="2.5"/><path d="m10.2 9 4.8 3-4.8 3z"/>'),
    series: tabIco('<rect x="3" y="7" width="18" height="12.5" rx="2.5"/><path d="m8.5 3 3.5 4 3.5-4"/>'),
    kids: tabIco('<circle cx="12" cy="12" r="9"/><path d="M8.2 14.2s1.4 2.1 3.8 2.1 3.8-2.1 3.8-2.1M9 9.6h.01M15 9.6h.01"/>'),
    search: tabIco('<circle cx="11" cy="11" r="7"/><path d="m20.5 20.5-4.4-4.4"/>'),
    list: tabIco('<path d="M12 20s-7-4.4-8.6-8.6C2.2 8.1 4.1 5.2 7.2 5.2c1.9 0 3.3 1 4.8 2.7 1.5-1.7 2.9-2.7 4.8-2.7 3.1 0 5 2.9 3.8 6.2C19 15.6 12 20 12 20z"/>'),
  };
  function setTabs(active) {
    if (!active) { tabs.hidden = true; document.body.classList.add("no-tabs"); return; }
    document.body.classList.remove("no-tabs");
    tabs.hidden = false;
    const items = (S.profile && S.profile.kids) ? [["kids", "Accueil", TAB_ICO.home], ["search", "Recherche", TAB_ICO.search], ["list", "Ma liste", TAB_ICO.list]] : [["home", "Accueil", TAB_ICO.home], ["movies", "Films", TAB_ICO.movies], ["series", "Séries", TAB_ICO.series], ["kids", "Kids", TAB_ICO.kids], ["discover", "Découvrir", TAB_ICO.search, 1], ["live", "Live TV", ICON.live, 1], ["search", "Recherche", TAB_ICO.search, 2], ["list", "Ma liste", TAB_ICO.list, 1], ["settings", "Profil", ICON.settings, 1]].filter(([k]) => k !== "live" || hasLive());
    tabs.classList.toggle("many", items.filter((x) => x[3] !== 1).length > 6);
    tabs.innerHTML = `<span class="tlogo" data-tab="home">${LOGO_SVG}</span>` + items.map(([k, l, i, desk]) => `<button class="tab ${desk === 2 ? "mob-only" : desk ? "desk-only" : ""} ${k === active || (k === "search" && active === "discover") ? "active" : ""}" data-tab="${k}"><span class="ico">${i}</span><span>${l}</span></button>`).join("")
      + (S.profile ? `<span class="tright"><button class="icon-btn" data-tab="search" aria-label="Rechercher">${ICON.search}</button><button class="tav" data-tab="profiles" aria-label="Changer de profil">${avatar(S.profile, "sm")}</button></span>` : "");
    tabs.querySelectorAll("[data-tab]").forEach((b) => b.addEventListener("click", () => {
      if (curHash() === "#/" + b.dataset.tab) window.scrollTo({ top: 0, behavior: "smooth" }); else go("#/" + b.dataset.tab);
    }));
  }

  const homeLayout = () => LS.get("home", { order: [], hidden: [], t: 0 });
  function setHome(h) { LS.set("home", { ...h, t: Date.now() }); changed(); }
  function applyHome(rows) {
    const h = homeLayout();
    const idx = (k) => { const i = h.order.indexOf(k); return i < 0 ? 1e9 : i; };
    return rows.filter((r) => !h.hidden.includes(r.key)).sort((a, b) => idx(a.key) - idx(b.key));
  }
  /** Appui long sur le titre d'une rangée : choisir sa place (ou la masquer). Marche sur Accueil, Films et Séries. */
  function moveSheet(sec) {
    const secs = [...document.querySelectorAll("#app .section[data-key]")];
    const keys = secs.map((x) => x.dataset.key), titles = secs.map((x) => x.querySelector(".st").textContent.trim());
    const cur = keys.indexOf(sec.dataset.key); if (cur < 0) return;
    const sh = document.createElement("div"); sh.className = "mv-sheet";
    sh.innerHTML = `<div class="mv-card"><b>Déplacer « ${esc(titles[cur])} »</b><small>Choisis son nouvel emplacement</small>
      <div class="mv-list">${titles.map((t, i) => `<button data-pos="${i}" class="${i === cur ? "on" : ""}"><i>${i + 1}</i><span>${i === cur ? "Position actuelle" : esc(t)}</span></button>`).join("")}</div>
      <div class="two-btn"><button class="btn" data-hide>Masquer</button><button class="btn primary" data-x>Annuler</button></div></div>`;
    document.body.appendChild(sh);
    const close = () => sh.remove();
    sh.addEventListener("click", (e) => {
      if (e.target === sh || e.target.closest("[data-x]")) return close();
      if (e.target.closest("[data-hide]")) { const h = homeLayout(); setHome({ ...h, hidden: [...new Set([...h.hidden, keys[cur]])] }); close(); toast("Rangée masquée (Réglages › Rangées des pageil pour la remettre)"); return route(); }
      const b = e.target.closest("[data-pos]"); if (!b) return;
      const to = Number(b.dataset.pos); if (to === cur) return close();
      const page = [...keys]; page.splice(to, 0, page.splice(cur, 1)[0]);
      // On garde l'ordre des autres pages : seules les places de cette page sont réattribuées
      const h = homeLayout(); const order = [...h.order]; keys.forEach((k) => { if (!order.includes(k)) order.push(k); });
      const slots = keys.map((k) => order.indexOf(k)).sort((x, y) => x - y);
      slots.forEach((sl, i) => (order[sl] = page[i]));
      setHome({ ...h, order }); close(); toast(`Déplacé en position ${to + 1}`); route();
    });
  }
  (() => {
    let t = null, sx = 0, sy = 0;
    const start = (e) => { const h = e.target.closest("#app .section[data-key] .section-title"); if (!h || e.target.closest("a,button")) return;
      const p = e.touches ? e.touches[0] : e; sx = p.clientX; sy = p.clientY;
      t = setTimeout(() => { t = null; if (navigator.vibrate) navigator.vibrate(15); moveSheet(h.closest(".section")); }, 500); };
    const cancel = () => { clearTimeout(t); t = null; };
    document.addEventListener("touchstart", start, { passive: true });
    document.addEventListener("touchmove", (e) => { const p = e.touches[0]; if (Math.abs(p.clientX - sx) + Math.abs(p.clientY - sy) > 10) cancel(); }, { passive: true });
    document.addEventListener("touchend", cancel); document.addEventListener("touchcancel", cancel);
    document.addEventListener("contextmenu", (e) => { const h = e.target.closest("#app .section[data-key] .section-title"); if (h) { e.preventDefault(); moveSheet(h.closest(".section")); } });
  })();
  /** Salutation selon l'heure : « Bonsoir » le soir et la nuit, « Bonjour » sinon. */
  const greetWord = () => { const h = new Date().getHours(); return h >= 18 || h < 6 ? "Bonsoir" : "Bonjour"; };
  /** Même barre du haut sur Accueil, Films, Séries, Live TV et Ma liste. */
  function topBar(title) {
    const p = S.profile;
    // Même en-tête que l'accueil : profil à gauche, recherche et réglages ronds à droite
    return `<header class="header topbar hb-like">
      <button class="hb-av" data-go="#/profiles" aria-label="Changer de profil">${avatar(p, "sm")}</button><span class="hb-hi mob-only"><small>${greetWord()}</small><b>${esc(p.name || "")}</b></span>${LOGO}<span class="spacer"></span>
      <button class="icon-btn round mob-only" data-go="#/list" aria-label="Ma liste">${ICON.heart}</button>
      <button class="icon-btn round dsk-only" data-go="#/search" aria-label="Rechercher">${ICON.search}</button>
      <button class="icon-btn round" data-go="#/settings" aria-label="Réglages">${ICON.settings}</button></header>
      ${title && title !== "Kids" ? `<h1 class="page-title">${esc(title)}</h1>` : ""}`;
  }
  document.addEventListener("click", (e) => { const g = e.target.closest("[data-go]"); if (g) go(g.dataset.go); });
  function navChips(active) {
    const items = [["home", "Accueil", ICON.home], ["movies", "Films", ICON.clap], ["series", "Séries", ICON.series], ["live", "Live TV", ICON.live]].filter(([k]) => k !== "live" || hasLive());
    return `<nav class="navchips">${items.map(([k, l, i]) => `<a class="nchip ${k === active ? "on" : ""}" href="#/${k}">${i}<span>${l}</span></a>`).join("")}</nav>`;
  }
  function buildRows(type, kidsMode) {
    const rows = [];
    catalogAddons().forEach((a) => a.manifest.catalogs.filter((c) => !catRequires(c) && !/talk/i.test(c.id + " " + c.name) && c.id !== "popular" && (!type || c.type === type) && (kidsMode || (S.profile && S.profile.kids) || !String(c.id).startsWith("kids"))).forEach((c) => {
      rows.push({ key: `${a.url}|${c.type}|${c.id}`, title: a.manifest.id === "com.linvo.cinemeta" ? catalogTitle(c.type, c.name) : ["tmdb", "tvo.freetv.fr"].includes(a.manifest.id) || a.manifest.id.startsWith("tvo.m3u.") ? c.name : `${c.name} · ${a.manifest.name}`, a, c, extra: {} });
    }));
    return smartSort(rows);
  }
  function genreSource(type) {
    for (const a of catalogAddons()) {
      const c = a.manifest.catalogs.find((c) => c.type === type && catSupports(c, "genre") && catOnlyRequires(c, "genre"));
      if (c) return { a, c };
    }
    return null;
  }

  function rowShell(row) {
    const sec = document.createElement("section");
    sec.className = "section"; sec.dataset.key = row.key;
    sec.innerHTML = `<h2 class="section-title"><span class="st">${stTitle(row.title)}</span><a href="#/catalog/${enc(row.key)}" aria-label="Voir tout">Voir tout ›</a></h2>
      <div class="row">${Array.from({ length: 6 }, () => isDesk() ? '<div class="ncard skeleton"></div>' : '<div class="pcard"><span class="pimg skeleton"></span></div>').join("")}</div>`;
    return sec;
  }
  /** Rangées de titres, remplies à l'approche. Règles communes avec la télé (SeenRows dans HomeScreen.kt), à garder identiques :
   *  un titre n'apparaît qu'une seule fois par page (la rangée la plus haute le garde), une saga au plus deux fois, les titres sans affiche sont écartés,
   *  une rangée est complétée avec les pages suivantes, et une rangée trop courte n'est pas montrée.
   *  « top » : titres déjà montrés plus haut (Top 10). « min » : nombre de titres au-dessous duquel une rangée TMDB est retirée. */
  function lazyRows(container, rows, onFirst, { top = null, min = 6 } = {}) {
    const took = (m) => { seen.add(m); const k = sagaKey(m); if (k) sagas.set(k, (sagas.get(k) || 0) + 1); };
    const FULL = 20, seen = seenTitles(), sagas = new Map(), busy = new Map(), wait = (ms) => new Promise((r) => setTimeout(r, ms));
    const topIds = top ? top.then((l) => (l || []).forEach(took), () => {}) : null;
    /** Titres de la rangée (vide : à retirer). Lève une erreur si la connexion a échoué : ce n'est pas une rangée vide. */
    const load = async (row, n) => {
      let end; busy.set(n, new Promise((r) => (end = r)));
      try {
        const tmdb = row.a.url === TMDB.URL;
        let all = await catalog(row.a, row.c, row.extra);
        // Les rangées du dessus choisissent d'abord ; au plus 4 s, pour qu'un catalogue lent ne bloque pas la page
        await Promise.race([Promise.all([topIds, ...[...busy].filter(([k]) => k < n).map(([, p]) => p)]), wait(4000)]);
        const raw = all.length;
        const kids = kidsNow() || String(row.c.id).startsWith("kids");
        // Une saga : un film par rangée et deux par page (Kids : deux par rangée)
        const fresh = () => { const here = seenTitles(), inRow = new Map();
          const l = all.filter((m) => { if (seen.has(m) || here.has(m)) return false; const k = sagaKey(m), n = inRow.get(k) || 0;
            if (k && (kids ? n >= 2 : n >= 1 || (sagas.get(k) || 0) >= 2)) return false; inRow.set(k, n + 1); here.add(m); return true; });
          const p = l.filter((m) => m.poster); return tmdb || p.length >= 6 ? p : l; };
        // Un lot fait 60 titres, ou 30 pour un catalogue Kids (déjà filtré)
        const step = kidsNow() || String(row.c.id).startsWith("kids") || row.extra.kids === "1" ? 30 : 60;
        for (let skip = step; tmdb && raw && skip <= 2 * step && fresh().length < FULL; skip += step) {
          const more = await catalog(row.a, row.c, { ...row.extra, skip }).catch(() => []);
          if (!more.length) break;
          const ids = new Set(all.map((m) => m.id)); all = all.concat(more.filter((m) => !ids.has(m.id)));
        }
        const f = fresh(), list = f.length >= (tmdb ? min : 4) || ((!tmdb || min < 6) && raw < 4 && f.length === raw) ? f : [];
        list.forEach(took);
        return list;
      } finally { busy.delete(n); end(); }
    };
    const fill = async (sec) => {
      const row = sec._row;
      // Panne de connexion : deux essais rapprochés, puis la rangée se cache et revient toute seule quand le catalogue répond
      let list = null;
      for (const pause of [1500, 4000, 15000, 30000, 60000, 0]) {
        if (!sec.isConnected) return;
        try { list = await load(row, sec._n); break; } catch { if (pause !== 1500) sec.hidden = true; }
        if (pause) await wait(pause);
      }
      if (!list || !list.length) return sec.remove();
      const line = sec.querySelector(".row"); if (!line) return; // page changée ou rangée refaite pendant le chargement
      line.innerHTML = list.map(isDesk() ? netCard : portraitHTML).join("");
      sec.hidden = false;
      if (onFirst) onFirst(list);
    };
    const io = new IntersectionObserver((entries) => entries.forEach((en) => { if (en.isIntersecting) { io.unobserve(en.target); fill(en.target); } }), { rootMargin: "400px 0px" });
    rows.forEach((r, n) => { const s = rowShell(r); s._row = r; s._n = n; container.appendChild(s); io.observe(s); });
  }

  // ------------------------------------------------------------------ écrans
  function screenProfiles() {
    setTabs(null);
    if (!S.profiles.length) return go("#/profile/new");
    let manage = false;
    // Ordre des profils : réservé au profil principal (administrateur), uniquement sur téléphone
    const canOrder = !!(S.profile && isAdmin(S.profile));
    const draw = () => {
      const n = S.profiles.length, last = LS.get("current", null);
      app.innerHTML = `<div class="profiles-screen who ${manage ? "managing" : ""}">${authWall()}${LOGO}
        <h1>${manage ? "Modifier quel profil ?" : "Qui regarde ?"}</h1>
        <div class="who-grid ${n <= 4 ? "few" : ""}">
          ${S.profiles.map((p, i) => { const off = !isAdmin(p) && p.disabled, note = off ? "Désactivé" : p.kids ? "Enfant" : "";
            return `<div class="who-c"><button class="who-p ${off ? "off" : ""} ${p.id === last ? "last" : ""}" data-p="${esc(p.id)}" style="--pc:${esc(p.color)}" aria-label="${manage ? "Modifier " : ""}${esc(p.name)}">
              <span class="who-av">${avatar(p)}${manage ? `<span class="who-ed">${ICON.edit}</span>` : p.pin ? `<span class="who-lk">${ICON.lock || AU_ICON.lock}</span>` : ""}</span>
              <b>${esc(p.name)}</b>${note ? `<small class="${off ? "off" : ""}">${note}</small>` : ""}</button>${manage && canOrder && n > 1 ? `<span class="who-mv"><button data-mv="${i}" data-d="-1" ${i ? "" : "disabled"} aria-label="Avancer ${esc(p.name)}">‹</button><button data-mv="${i}" data-d="1" ${i < n - 1 ? "" : "disabled"} aria-label="Reculer ${esc(p.name)}">›</button></span>` : ""}</div>`; }).join("")}
        </div>
        <div class="who-act"><button class="btn ${manage ? "primary" : ""}" id="manage">${manage ? ICON.check + " Terminé" : ICON.edit + " Modifier"}</button>${!manage && n < 10 ? `<button class="btn" data-new>${ICON.plus} Ajouter</button>` : ""}</div>
      </div>`;
      app.querySelectorAll("[data-mv]").forEach((m) => m.addEventListener("click", (e) => {
        e.stopPropagation();
        const i = +m.dataset.mv, j = i + +m.dataset.d;
        if (j < 0 || j >= S.profiles.length) return;
        const [mv] = S.profiles.splice(i, 1); S.profiles.splice(j, 0, mv);
        LS.set("porder", S.profiles.map((p) => p.id)); LS.set("porder_t", Date.now());
        saveProfiles(); draw();
      }));
      app.querySelectorAll("[data-p]").forEach((b) => b.addEventListener("click", () => {
        const p = S.profiles.find((x) => x.id === b.dataset.p);
        if (manage) {
          // Seul l'administrateur modifie les autres profils (et chaque profil se modifie lui-même, avec son code)
          return (async () => {
            if (p.pin && !(S.profile && isAdmin(S.profile) && S.profile.id !== p.id)) { if (!(await unlockProfile(p, `Modifier ${p.name}`))) return; }
            go("#/profile/" + enc(p.id));
          })();
        }
        (async () => {
          if (p.pin) { if (!(await unlockProfile(p))) return; offerBio(p); }
          const blk = profileBlock(p); if (blk) return toast(blk, 4500);
          selectProfile(p); go("#/home");
        })();
      }));
      const add = app.querySelector("[data-new]"); if (add) add.addEventListener("click", () => go("#/profile/new"));
      $("#manage").addEventListener("click", () => { manage = !manage; draw(); });
    };
    draw();
  }

  function screenProfileEdit(id) {
    setTabs(null);
    const existing = S.profiles.find((p) => p.id === id);
    let color = existing ? existing.color : COLORS[S.profiles.length % COLORS.length];
    let icon = existing ? existing.icon || "" : "";
    let kids = !!(existing && existing.kids), pin = existing ? existing.pin || null : null;
    const admin = !!(existing && isAdmin(existing));
    const canAdmin = !S.profiles.length || (S.profile && isAdmin(S.profile));
    const initial = () => esc((name && name.value.trim() || (existing ? existing.name : "") || "A").slice(0, 1).toUpperCase());
    let name = null;
    app.innerHTML = `<div class="profiles-screen ped" id="ped">
      <div class="ped-pv"><div id="av"></div><b id="pvName"></b></div>
      <div class="ped-f">
        <h1>${existing ? "Modifier le profil" : "Nouveau profil"}</h1>
        <label class="ped-l" for="name">Prénom</label>
        <input class="field" id="name" maxlength="16" placeholder="Prénom" value="${esc(existing ? existing.name : "")}" autocomplete="off" autocapitalize="words" enterkeyhint="done">
        <span class="ped-l">Couleur</span>
        <div class="ped-c">${COLORS.map((c, i) => `<button class="${c === color ? "on" : ""}" data-c="${c}" style="background:${c}" aria-label="Couleur ${i + 1}" aria-pressed="${c === color}">${ICON.check}</button>`).join("")}</div>
        <span class="ped-l">Image</span>
        <div class="ped-i">${AVATAR_ICONS.map((ic) => `<button class="${ic === icon ? "on" : ""}" data-ic="${ic}" aria-label="${ic ? "Image " + ic : "Initiale du prénom"}" aria-pressed="${ic === icon}">${ic || initial()}</button>`).join("")}</div>
        <div class="card popt"><label class="sw"><span><b>Profil enfant</b><small>Uniquement films et dessins animés pour enfants</small></span><input type="checkbox" id="kids" ${kids ? "checked" : ""}><i></i></label>
          <label class="sw"><span><b>Code PIN</b><small>${pin ? "Code actif. Décoche pour le retirer." : "Protège ce profil par un code à 4 chiffres"}</small></span><input type="checkbox" id="pinOn" ${pin ? "checked" : ""}><i></i></label>
          ${canAdmin ? `<label class="sw"><span><b>Profil principal</b><small>Gère les add-ons et les accès des autres profils de ce compte</small></span><input type="checkbox" id="adm" ${admin ? "checked" : ""}><i></i></label>` : ""}</div>
        ${existing ? `<button class="ped-del" id="del">${ICON.trash} Supprimer ce profil</button>` : ""}
      </div>
      <div class="ped-bar">${S.profiles.length ? `<button class="btn" id="cancel">Annuler</button>` : ""}<button class="btn primary" id="save">${ICON.check} Enregistrer</button></div></div>`;
    name = $("#name");
    const redraw = () => {
      $("#av").innerHTML = avatar({ name: name.value.trim() || "?", color, icon }); $("#pvName").textContent = name.value.trim() || "Prénom";
      $("#ped").style.setProperty("--pc", color); app.querySelector('[data-ic=""]').textContent = (name.value.trim() || "A").slice(0, 1).toUpperCase(); applyAccent(color);
    };
    redraw();
    name.addEventListener("keydown", (e) => { if (e.key === "Enter") name.blur(); });
    app.querySelectorAll("[data-ic]").forEach((b) => b.addEventListener("click", () => {
      icon = b.dataset.ic; app.querySelectorAll("[data-ic]").forEach((x) => { x.classList.toggle("on", x === b); x.setAttribute("aria-pressed", x === b); }); redraw();
    }));
    $("#kids").addEventListener("change", (e) => (kids = e.target.checked));
    $("#pinOn").addEventListener("change", async (e) => {
      if (!e.target.checked) { pin = null; return; }
      const a = await askPin("Choisis un code"); if (a === null) { e.target.checked = !!pin; return; }
      const b = await askPin("Confirme le code"); if (a !== b) { e.target.checked = !!pin; return toast("Les codes ne correspondent pas"); }
      pin = await pinHash(a); toast("Code enregistré");
    });
    name.addEventListener("input", redraw);
    app.querySelectorAll("[data-c]").forEach((b) => b.addEventListener("click", () => {
      color = b.dataset.c; app.querySelectorAll("[data-c]").forEach((x) => { x.classList.toggle("on", x === b); x.setAttribute("aria-pressed", x === b); }); redraw();
    }));
    $("#save").addEventListener("click", () => {
      const v = name.value.trim(); if (!v) { name.focus(); return toast("Indique un prénom"); }
      const admEl = $("#adm"); const wantAdmin = admEl ? admEl.checked : admin;
      if (wantAdmin) S.profiles.forEach((x) => { if (x.admin && (!existing || x.id !== existing.id)) { x.admin = false; x.t = Date.now(); } });
      const extra = { icon, kids, pin, admin: wantAdmin, t: Date.now() };
      if (existing) Object.assign(existing, { name: v, color, ...extra });
      else S.profiles.push({ id: "p" + Date.now().toString(36), name: v, color, ...extra, admin: wantAdmin || !S.profiles.length });
      saveProfiles();
      if (S.profile && existing && S.profile.id === existing.id) S.profile = existing;
      applyAccent(S.profile ? S.profile.color : color); toast("Profil enregistré");
      go("#/profiles");
    });
    if (existing) $("#del").addEventListener("click", () => {
      if (!confirm(`Supprimer le profil « ${existing.name} » ?`)) return;
      S.profiles = S.profiles.filter((p) => p.id !== existing.id);
      LS.set("profdel", { ...LS.get("profdel", {}), [existing.id]: Date.now() });
      saveProfiles();
      LS.del("lib." + existing.id); LS.del("prog." + existing.id); LS.del("libdel." + existing.id);
      if (S.profile && S.profile.id === existing.id) S.profile = null;
      go("#/profiles");
    });
    const c = $("#cancel"); if (c) c.addEventListener("click", () => { applyAccent(S.profile ? S.profile.color : ""); go("#/profiles"); });
  }

  /** Top 10 de la semaine (films et séries mélangés), affiché en premier sur l'accueil. */
  /** Top 10 de la semaine : vrai classement TMDB. Accueil/Découvrir = films et séries mélangés selon leur popularité réelle. */
  async function top10Items(type) {
    const path = type === "movie" ? "/trending/movie/week" : type === "series" ? "/trending/tv/week" : "/trending/all/week";
    const r = await tget(path);
    const out = [], seen = seenTitles();
    for (const o of r.results || []) {
      const t = o.media_type === "tv" || type === "series" ? "series" : o.media_type === "movie" || type === "movie" ? "movie" : null;
      if (!t || !featured(o)) continue;
      const m = tpreview(o, t);
      if (!m || !m.poster || seen.has(m)) continue;
      seen.add(m); out.push(m);
      if (out.length === 10) break;
    }
    return out;
  }
  const t10HTML = (list) => list.map((m, i) => `<button class="t10 h" data-open="${esc(m.type)}|${esc(m.id)}" aria-label="${i + 1}. ${esc(m.name)}"><span class="t10img"><img src="${esc(m.background || m.poster)}" alt="" loading="lazy" decoding="async" onerror="if(this.src!=='${esc(m.poster)}')this.src='${esc(m.poster)}'"><span class="t10shade"></span><span class="t10n">${i + 1}</span><span class="t10t">${esc(m.name)}</span></span></button>`).join("");
  function top10Section(type) {
    const sec = document.createElement("section"); sec.className = "section"; sec.hidden = true;
    sec.innerHTML = `<h2 class="section-title"><span class="st">${ICON.trophy}Top 10 ${type === "movie" ? "films de la semaine" : type === "series" ? "séries de la semaine" : "de la semaine"}</span></h2><div class="row top10"></div>`;
    if (tmdbOn()) (async () => {
      try {
        const mix = await top10Items(type);
        if (mix.length < 3) return;
        sec.querySelector(".row").innerHTML = t10HTML(mix);
        sec.hidden = false;
      } catch { /* hors ligne */ }
    })();
    return sec;
  }
  /** « Selon ton humeur » : tuiles colorées (Films et Séries), chacune ouvre son catalogue complet. */
  const moodRow = (c) => ({ key: "mood|" + c.id, title: c.name, a: TMDB.addon, c: tcat(c.type, c.id, c.name), extra: {} });
  function moodSection(type) {
    const list = MOOD_CATS.filter((c) => c.type === type); if (!list.length || !tmdbOn()) return null;
    const sec = document.createElement("section"); sec.className = "section";
    sec.innerHTML = `<h2 class="section-title"><span class="st">${ICON.star || ICON.heart}Selon ton humeur</span></h2><div class="moods">${list.map((c) =>
      `<a class="mood" href="#/catalog/${enc("mood|" + c.id)}" data-mood="${esc(c.id)}" style="--c:${/^#[0-9a-f]{6}$/i.test(c.color || "") ? c.color : "#334155"}"><span class="mshade"></span><i aria-hidden="true">${esc(c.emoji || "")}</i><b>${esc(c.name)}</b></a>`).join("")}</div>`;
    // Images : chargées seulement quand la rangée approche, une différente par tuile
    const io = new IntersectionObserver(async (e) => {
      if (!e[0].isIntersecting) return; io.disconnect();
      const used = new Set();
      for (const c of list) {
        if (!sec.isConnected) return;
        try { const m = (await catalog(TMDB.addon, moodRow(c).c, {})).find((x) => x.background && !used.has(x.id)); if (!m) continue; used.add(m.id);
          sec.querySelector(`[data-mood="${c.id}"]`).insertAdjacentHTML("afterbegin", `<img src="${esc(m.background)}" alt="" loading="lazy" decoding="async" onerror="this.remove()">`); } catch { /* tuile sans image */ }
      }
    }, { rootMargin: "300px 0px" });
    io.observe(sec);
    return sec;
  }
  /** Catégories (tuiles) avec bascule Films / Séries. */
  function categoriesSection() {
    const sec = document.createElement("section"); sec.className = "section";
    sec.innerHTML = `<h2 class="section-title"><span class="st">${ICON.grid}Catégories</span><span class="seg" id="catSeg"><button class="on" data-t="movie">Films</button><button data-t="series">Séries</button></span></h2><div class="catTiles">${genreTilesHTML("movie")}</div>`;
    fillGenreImages(sec);
    sec.querySelector("#catSeg").addEventListener("click", (e) => { const b = e.target.closest("[data-t]"); if (!b) return;
      sec.querySelectorAll("#catSeg button").forEach((x) => x.classList.toggle("on", x === b));
      sec.querySelector(".catTiles").innerHTML = genreTilesHTML(b.dataset.t); fillGenreImages(sec); sec.querySelector(".gtiles").scrollLeft = 0; });
    // Téléphone : les catégories défilent toutes seules (une par une), pause dès qu'on touche
    if (!isDesk()) {
      sec.classList.add("gcar");
      let hold = 0;
      const touch = () => { hold = Date.now(); };
      sec.addEventListener("touchstart", touch, { passive: true }); sec.addEventListener("pointerdown", touch);
      const t = setInterval(() => {
        if (!document.body.contains(sec)) return clearInterval(t);
        if (document.hidden || Date.now() - hold < 7000 || !$("#player").hidden) return;
        const g = sec.querySelector(".gtiles"), tile = g && g.querySelector(".gtile"); if (!tile) return;
        const r = g.getBoundingClientRect(); if (r.bottom < 0 || r.top > innerHeight) return;
        const step = tile.getBoundingClientRect().width + 12;
        if (g.scrollLeft + g.clientWidth >= g.scrollWidth - 8) g.scrollTo({ left: 0, behavior: "smooth" });
        else g.scrollBy({ left: step, behavior: "smooth" });
      }, 3500);
    }
    return sec;
  }

  /** Carte « Continuer à regarder » : la même sur l'accueil, Films, Séries, Kids et Ma liste. */
  const contCard = (x) => { const next = isNextEp(x), li = S.lib.find((y) => y.id === x.metaId) || {}, art = contArt(x), po = x.poster || li.poster || ""; return `
        <button class="ccard" data-resume="${esc(x.type)}|${esc(x.metaId)}|${esc(x.videoId)}" data-menu="cont|${esc(x.videoId)}">
          <span class="cimg">${art ? `<img src="${esc(art)}" alt="" loading="lazy" decoding="async" onerror="if(this.dataset.p!=1&&'${esc(po)}'){this.dataset.p=1;this.src='${esc(po)}'}else this.remove()">` : ""}</span><span class="cshade"></span>
          <span class="cplay">${ICON.play}</span>
          <span class="cinfo"><b>${esc(x.name || li.name || "")}</b><span>${x.season != null ? `S${x.season} · É${x.episode} · ` : ""}${next ? "Épisode suivant" : `<span class="dsk-only">Reprendre à ${fmtClock(x.position / 1000)} · </span>reste ${fmtMin(Math.max(1, (x.duration - x.position) / 60000))}`}</span></span>
          ${next ? "" : `<span class="cbar"><i style="width:${Math.round(fraction(x) * 100)}%"></i></span>`}
        </button>`; };

  function screenBrowse(type) {
    setTabs(type === "movie" ? "movies" : type === "series" ? "series" : "home");
    const p = S.profile;
    // Récupère la position exacte venant de la télé / des autres appareils (au plus toutes les 20 s)
    if (!type && Date.now() - (window.__homePull || 0) > 20000) { window.__homePull = Date.now(); syncNow().then((ch) => { if (ch && $("#player").hidden && /^#\/(home)?$/.test(curHash() || "#/")) route(); }); }
    app.innerHTML = (type ? topBar(typeLabel(type)) : `<header class="header homebar">
        <button data-go="#/profiles" aria-label="Changer de profil">${avatar(p, "sm")}</button>
        <span class="hb-hi"><small>${greetWord()}</small><b>${esc(p.name || "")}</b></span>
        <button class="icon-btn round mob-only" data-go="#/list" aria-label="Ma liste">${ICON.heart}</button>
        <button class="icon-btn round dsk-only" data-go="#/discover" aria-label="Rechercher">${ICON.search}</button>
        <button class="icon-btn round" data-go="#/settings" aria-label="Réglages">${ICON.settings}</button></header>`)
      + `<div id="upd"></div>${!navigator.onLine && DLP() ? `<div class="pad off-wrap"><button class="off-bn" id="offBn" aria-label="Pas de connexion Internet, voir tes films et séries téléchargés">${I_DL}<span><b>Pas de connexion Internet</b><small>Regarde tes films et séries téléchargés</small></span><i>›</i></button></div>` : ""}${type ? `<div id="hero"></div><div id="rows"></div>` : `<div id="hero"></div><div id="rows"></div>${!(S.profile && S.profile.kids) ? `<section class="hx mob-only" id="htiles"></section>` : ""}`}`;
    // Accueil sans en-tête en mémoire : on réserve tout de suite la place exacte du héros
    // (mêmes classes et mêmes hauteurs que le carrousel final), pour que « Continuer à regarder »
    // et les tuiles ne sautent pas quand il arrive. Le rendu du héros remplace ce bloc tout seul ;
    // hors ligne, pas de réservation (les règles « #hero:empty » gardent le contenu sous l'en-tête).
    if (!type && navigator.onLine && !HERO_CACHE.home) { const hh = $("#hero"); if (hh) { hh.innerHTML = `<div class="car-wrap fullhero hero-skel hero-skel-mob" aria-hidden="true"></div><div class="hero3 hero-skel hero-skel-dsk" aria-hidden="true"></div>`;
      setTimeout(() => { const h2 = $("#hero"); if (h2 && h2.querySelector(".hero-skel")) h2.innerHTML = ""; }, 10000); } }
    const ob = $("#offBn"); if (ob) ob.addEventListener("click", () => { LS.set("listui", { ...LS.get("listui", {}), tab: "dl" }); go("#/list"); });
    const rowsEl = $("#rows");

    const hidden = type ? [] : homeLayout().hidden;
    const cont = continueWatching().filter((x) => !type || x.type === type);
    if (cont.length && !hidden.includes("continue")) {
      const sec = document.createElement("section"); sec.className = "section";
      sec.innerHTML = `<h2 class="section-title"><span class="st">${ICON.play}${type === "movie" ? "Films à terminer" : type === "series" ? "Séries à terminer" : "Continuer à regarder"}</span></h2><div class="row">${cont.map(contCard).join("")}</div>`;
      sec.querySelectorAll("[data-resume]").forEach((b) => b.addEventListener("click", () => {
        const [t, m, v] = b.dataset.resume.split("|"); go(`#/sources/${enc(t)}/${enc(m)}/${enc(v)}`);
      }));
      rowsEl.appendChild(sec);
    }
    const lib = myList().filter((x) => !type || x.type === type);
    if (type && lib.length && !hidden.includes("library")) {
      const sec = document.createElement("section"); sec.className = "section";
      sec.innerHTML = `<h2 class="section-title"><span class="st">${ICON.heart}Ma liste</span><a href="#/list">Voir tout ›</a></h2><div class="row">${lib.map(landHTML).join("")}</div>`;
      rowsEl.appendChild(sec);
    }
    // Profil enfant : pas de Top 10 (titres pour adultes), comme sur la télé
    const withTop = !!type && type !== "none" && !hidden.includes("top10") && !(S.profile && S.profile.kids);
    if (withTop) rowsEl.appendChild(top10Section(type));
    if (false && !hidden.includes("genres")) rowsEl.appendChild(categoriesSection());
    // Plateformes (Netflix, Prime Video, Disney+…) : ouvre le catalogue de la plateforme ; pas pour les profils enfants
    if (false && tmdbOn() && !hidden.includes("platforms") && !(S.profile && S.profile.kids)) {
      const ps = document.createElement("section"); ps.className = "section";
      ps.innerHTML = `<h2 class="section-title"><span class="st">${ICON.tv || ICON.play}Plateformes</span><a href="#/platforms" aria-label="Voir toutes les plateformes">Voir tout ›</a></h2><div class="ptiles">${PROVIDERS.map(([id, n, c]) => provTile(id, n, c)).join("")}</div>`;
      rowsEl.appendChild(ps); refreshProvTiles(); addExtraProvTiles(ps.querySelector(".ptiles"));
        setTimeout(() => PROVIDERS.forEach(([id]) => provPool(id)), 4000);
    }
    if (false && tmdbOn() && !hidden.includes("collections")) {
      const cs = document.createElement("section"); cs.className = "section";
      cs.innerHTML = `<h2 class="section-title"><span class="st">${ICON.layers}Sagas et collections</span><a href="#/collections" aria-label="Voir tout">Voir tout ›</a></h2><div class="row colrow" id="colrow"><div class="empty small">Chargement des sagas…</div></div>`;
      rowsEl.appendChild(cs);
      loadCollections((list) => { const r = $("#colrow"); if (r) r.innerHTML = list.slice(0, 24).map(colCard).join(""); }, S.profile && S.profile.kids);
    }
    const rows = pageRows(applyHome(buildRows(type || null)));
    if (type && !rows.length) rowsEl.insertAdjacentHTML("beforeend", `<div class="empty"><h2>Aucun catalogue</h2>Ajoute un add-on de catalogue dans Réglages.</div>`);
    let heroDone = false;
    // En revenant sur l'accueil : l'en-tête déjà connu s'affiche tout de suite, avant les rangées
    // Raccourcis en tuiles (comme sur la télé) : image d'un titre du moment + libellé
    const fillTiles = (l) => { const t = $("#htiles"); if (!t) return;
      // Une image différente par tuile : chaque image piochée est réservée (même adresse ou même titre
      // déjà pris = écarté pour les tuiles suivantes). Films préfère un film, Séries une série, Soirée un
      // film ; Ma liste pioche d'abord dans la bibliothèque. Pas assez d'images distinctes = la tuile
      // reste sans image (fond du thème + libellé) plutôt que de répéter celle d'à côté.
      const usedSrc = new Set(), usedId = new Set();
      const take = (m) => { const src = m && (m.background || m.poster) || ""; if (!src || usedSrc.has(src) || (m.id && usedId.has(m.id))) return ""; usedSrc.add(src); if (m.id) usedId.add(m.id); return src; };
      const pick = (pred) => { for (const m of l) { if (pred && !pred(m)) continue; const s = take(m); if (s) return s; } return ""; };
      const pickAny = () => pick(null);
      let liste = ""; const ml = myList(); for (const x of ml) { const s = take(x); if (s) { liste = s; break; } }
      const n = ml.length, nPl = PROVIDERS.slice(0, 3).map((x) => x[1]).join(", ");
      const card = (h, ic, title, sub, src, wide) => `<a class="hxc${wide ? " hx-w" : ""}" href="${h}">${src ? `<img src="${esc(src)}" alt="" loading="lazy" decoding="async" onerror="this.remove()">` : ""}${ic}<b>${title}</b><small>${esc(sub)}</small>${wide ? '<span class="hx-go">Choisir</span>' : ""}</a>`;
      // Films, Séries, Kids et Recherche sont déjà dans la barre du bas : ici, le reste
      t.innerHTML = `<h2 class="hx-t">Explorer</h2><div class="hx-g">`
        + card("#/soiree", ICON.moon, "Quoi regarder ?", "Une idée selon ton envie", pick((m) => m.type === "movie") || pickAny(), true)
        + card("#/list", ICON.heart, "Ma liste", n ? `${n} titre${n > 1 ? "s" : ""}` : "Encore vide", liste)
        + (tmdbOn() ? card("#/platforms", ICON.series, "Plateformes", nPl, pickAny()) + card("#/studios/movie", ICON.clap, "Studios", "Disney, Pixar, Marvel…", pickAny()) + card("#/collections", ICON.layers, "Sagas", "Les films à la suite", pickAny()) : "") + `</div>`; };
    if (!type && HERO_CACHE.home) fillTiles(HERO_CACHE.home.list);
    // Accueil : carrousel en haut, puis Continuer à regarder, puis les raccourcis
    if (!type && HERO_CACHE.home && $("#hero")) (isDesk() ? renderHero : renderCarousel)($("#hero"), HERO_CACHE.home.list, HERO_CACHE.home.top);
    // Accueil : seulement « Continuer à regarder » + raccourcis (+ affiche) ; les rangées de catalogue n'y sont plus
    if (!type && !HERO_CACHE.home) fillTiles([]);
    const onRows = (list) => {
      if (heroDone) return; heroDone = true;
      // Films et Séries : pas d'affiche qui défile, la page commence par les rangées
      if (type) { const h = $("#hero"); if (h) h.remove(); return; }
      // Accueil : l'en-tête montre le Top 10 de la semaine (catalogue de secours si le Top 10 ne répond pas ; profil enfant : catalogues enfants)
      const show = (l, top) => { if (!l.length) { const hh = $("#hero"); if (hh && hh.querySelector(".hero-skel")) hh.innerHTML = ""; return; } if (!$("#hero")) return;
        const sig = l.slice(0, 10).map((m) => m.id).join(",");
        if (HERO_CACHE.home && HERO_CACHE.home.sig === sig && $("#hero").childElementCount) return; // même en-tête : on ne le refait pas (pas de clignotement)
        HERO_CACHE.home = { sig, list: l, top }; (isDesk() ? renderHero : renderCarousel)($("#hero"), l, top); fillTiles(l); };
      if (tmdbOn() && !(S.profile && S.profile.kids)) top10Items(null).then((t) => (t && t.length >= 3 ? show(t, true) : show(list))).catch(() => show(list));
      else show(list);
    };
    if (type || !(tmdbOn() && !(S.profile && S.profile.kids))) lazyRows(type ? rowsEl : document.createElement("div"), rows, onRows, { top: withTop && tmdbOn() ? top10Items(type) : null, min: rows.length <= 3 ? 1 : 6 }); else onRows([]);
    // Films et Séries : les meilleurs catalogues d'abord, puis « Selon ton humeur » et « Studios » glissés entre les rangées (même ordre que la télé)
    if (type && !(S.profile && S.profile.kids)) {
      const cats = [...rowsEl.children].filter((x) => x._row), put = (sec, n) => sec && rowsEl.insertBefore(sec, cats[n] || null);
      put(moodSection(type), 3); if (type !== "none" && tmdbOn()) put(studioSection(type), 6);
    }
  }


  /** Page Kids : films et dessins animés récents pour les enfants (peu de séries, beaucoup de films). */
  function screenKids() {
    setTabs("kids");
    const GROUPS = [["all", "Tout", null, "🌈", "#3d7cff"], ["new", "Nouveautés", ["kids_new"], "🎬", "#ef4444"], ["tiny", "Tout-petits", ["kids_tiny"], "🧸", "#f59e0b"],
      ["anim", "Animation", ["kids_anim", "kids_tv"], "🎨", "#a855f7"], ["fam", "En famille", ["kids", "kids_fun", "kids_adv"], "🏠", "#22c55e"],
      ["plat", "Disney · Netflix · Prime", ["kids_disney", "kids_netflix", "kids_prime"], "🏰", "#0ea5e9"], ["sagas", "Sagas", [], "⭐", "#ec4899"]];
    const KTILES = [["Nouveautés", "movie", "kids_new"], ["Animation", "movie", "kids_anim"], ["Dessins animés", "series", "kids_tv"], ["Tout-petits", "series", "kids_tiny"],
      ["Comédies", "movie", "kids_fun"], ["Aventures", "movie", "kids_adv"], ["Séries enfants", "series", "kids"], ["Disney+", "movie", "kids_disney"],
      ["Netflix", "movie", "kids_netflix"], ["Prime Video", "movie", "kids_prime"], ["Tous les films", "movie", "kids"]];
    const st = { f: "all" };
    const allRows = buildRows(null, true).filter((r) => String(r.c.id).startsWith("kids"));
    app.innerHTML = topBar("Kids") + `<div class="kidspage"><div id="hero"></div>
      <div class="kidshello">${S.profile && S.profile.kids ? `<b>Salut ${esc(S.profile.name)} !</b>` : ""}<span>Que veux-tu regarder ?</span></div>
      <div id="kidscont"></div>
      <div class="hometiles kidtiles" id="ktl"><a class="htile htile-w mob-only" href="#/soiree/kids" data-ksoi><span class="hshade"></span><span class="hlab">Quoi regarder ?<small>Une idée selon ton envie</small></span><span class="hx-go">Choisir</span></a>${KTILES.map(([l, t, id]) => { const r = allRows.find((x) => x.c.type === t && String(x.c.id) === id);
        return r ? `<a class="htile" href="#/catalog/${enc(r.key)}" data-kt="${esc(r.key)}"><span class="hshade"></span><span class="hlab">${esc(l)}</span></a>` : ""; }).join("")}
        ${kidsNow() ? `<a class="htile" href="#/list"><span class="hshade"></span><span class="hlab">Ma liste</span></a>` : ""}</div>
      <div id="rows"></div></div>`;
    // Profil enfant : « Continuer à regarder » aussi sur la page Kids, pour reprendre film ou série
    // Seulement les reprises du profil enfant : ouverte depuis un profil adulte, la page Kids ne montre rien de ce qu'il regarde
    const drawCont = () => { const cont = kidsNow() ? continueWatching() : []; const kc = $("#kidscont");
      if (kc && cont.length) {
        kc.innerHTML = `<section class="section"><h2 class="section-title"><span class="st">${ICON.play}Continuer à regarder</span></h2><div class="row">${cont.map(contCard).join("")}</div></section>`;
        kc.querySelectorAll("[data-resume]").forEach((b) => b.addEventListener("click", () => {
          const [t, m, v] = b.dataset.resume.split("|"); go(`#/sources/${enc(t)}/${enc(m)}/${enc(v)}`);
        }));
      } };
    drawCont();
    // Images des tuiles : la première image de chaque thème qui n'est pas déjà prise par une autre tuile
    const ktUsed = new Set();
    const ktImg = (el, l) => { const src = (l || []).map((x) => x.background || x.poster).find((u) => u && !ktUsed.has(u));
      if (!src || !el || !el.isConnected || el.querySelector("img")) return; ktUsed.add(src);
      el.insertAdjacentHTML("afterbegin", `<img src="${esc(src)}" alt="" loading="lazy" decoding="async">`); };
    $("#ktl").querySelectorAll("[data-kt]").forEach((el) => { const r = allRows.find((x) => x.key === el.dataset.kt);
      if (r) catalog(r.a, r.c, {}).then((l) => { ktImg(el, l); if (r.c.id === "kids") ktImg($("#ktl [data-ksoi]"), l); }).catch(() => {}); });
    const listTile = $("#ktl").querySelector('[href="#/list"]');
    if (listTile) ktImg(listTile, myList());
    kidsWarm(() => { if (!listTile || !listTile.isConnected) return; drawCont(); ktImg(listTile, myList()); });
    const rowsEl = $("#rows");
    let heroDone = false;
    const sagas = () => {
      if (!tmdbOn()) return;
      const cs = document.createElement("section"); cs.className = "section";
      cs.innerHTML = `<h2 class="section-title"><span class="st"><span class="kemo">🎞️</span>Sagas pour enfants</span><a href="#/collections/kids" aria-label="Voir tout">Voir tout ›</a></h2><div class="row colrow" id="colrow"></div>`;
      cs.hidden = true; // montrée seulement quand il y a des sagas dedans
      rowsEl.insertBefore(cs, st.f === "all" ? rowsEl.children[4] || null : rowsEl.firstChild);
      loadCollections((list) => { if (!list.length) return; cs.querySelector(".row").innerHTML = list.slice(0, 24).map(colCard).join(""); cs.hidden = false; }, true);
    };
    const draw = () => {
      rowsEl.innerHTML = "";
      const ids = (GROUPS.find((g) => g[0] === st.f) || [])[2];
      const rows = ids ? allRows.filter((r) => ids.includes(String(r.c.id))) : st.f === "all" ? pageRows(allRows) : [];
      if (!allRows.length) rowsEl.innerHTML = `<div class="empty"><h2>Pas de catalogue</h2>Ajoute ta clé TMDB dans Réglages pour voir les films pour enfants.</div>`;
      else if (st.f !== "sagas") {
        if (HERO_CACHE.kids && $("#hero")) (isDesk() ? renderHero : renderCarousel)($("#hero"), HERO_CACHE.kids.list);
        lazyRows(rowsEl, rows, (list) => { if (!heroDone && list.length) { heroDone = true; const sig = list.slice(0, 10).map((m) => m.id).join(",");
          if (HERO_CACHE.kids && HERO_CACHE.kids.sig === sig && $("#hero") && $("#hero").childElementCount) return;
          HERO_CACHE.kids = { sig, list }; (isDesk() ? renderHero : renderCarousel)($("#hero"), list); } }, { min: rows.length <= 3 ? 1 : 6 });
      }
      if (st.f === "all" || st.f === "sagas") sagas();
    };
    app.querySelectorAll("[data-k]").forEach((b) => b.addEventListener("click", () => {
      st.f = b.dataset.k;
      app.querySelectorAll("[data-k]").forEach((x) => x.classList.toggle("on", x === b));
      draw();
    }));
    draw();
  }

  // ------------------------------------------------------------------ bandes-annonces (TMDB → YouTube), en français si possible
  /** Ordre des vidéos : français de France, puis québécois, puis anglais, puis les autres langues (toutes acceptées). */
  const vidRank = (v) => v.iso_639_1 === "fr" ? (v.iso_3166_1 === "CA" ? 1 : 0) : v.iso_639_1 === "en" ? 2 : 3;
  // Score fin : VF annoncée dans le titre, officielle, haute définition et récente d'abord
  const vidScore = (v) => {
    const n = String(v.name || "").toLowerCase();
    let sc = vidRank(v) * 100;
    if (/\bvf\b|version française|doublage|doublée/.test(n)) sc -= 40;
    if (/vostfr|sous-titr/.test(n)) sc -= 15;
    if (/\bvo\b|version originale/.test(n) && vidRank(v) > 1) sc += 10;
    if (v.official) sc -= 20;
    if ((v.size || 0) >= 1080) sc -= 8; else if ((v.size || 0) >= 720) sc -= 4; else sc += 40; // image floue : seulement s'il n'y a rien de mieux dans cette langue
    if (/red band|restricted/.test(n)) sc += 25;
    return sc;
  };
  const vidList = (r) => {
    const seen = new Set();
    return (r.results || []).filter((v) => v.site === "YouTube" && v.key && !seen.has(v.key) && seen.add(v.key))
      .map((v, i) => [v, i]).sort((x, y) => vidScore(x[0]) - vidScore(y[0]) || String(y[0].published_at || "").localeCompare(String(x[0].published_at || "")) || x[1] - y[1]).map((x) => x[0]);
  };
  const VID_LANGS = { language: "fr-FR", include_video_language: "fr,en,null" };
  /** Meilleure bande-annonce : en français, sinon québécoise, sinon la version originale (anglais, sous-titrée en français par le lecteur YouTube). */
  /** Recherche YouTube d'une bande-annonce VF/VOSTFR via le relais TVO (TMDB n'a souvent que la VO). */
  async function ytTrailerVF(m) {
    if (!m.name) return null;
    try {
      const year = String(m.releaseInfo || "").slice(0, 4);
      const q = `${m.name} ${year} bande annonce VF`;
      const r = await (await fetch("https://tvo-relais.tvo-relais-dn.workers.dev/yt?q=" + encodeURIComponent(q))).json();
      const hit = (r.results || []).find((v) => /vf|vostfr|version française|sous-titr/i.test(v.name)) || (r.results || [])[0];
      return hit ? { key: hit.key, name: hit.name, type: "Trailer", iso_639_1: "fr", published_at: year } : null;
    } catch { return null; }
  }
  /** Secours Dailymotion : beaucoup de bandes-annonces VF anciennes y sont, API publique sans clé. */
  async function dmTrailerVF(m) {
    if (!m.name) return null;
    try {
      const year = String(m.releaseInfo || "").slice(0, 4);
      const q = encodeURIComponent(`${m.name} ${year} bande annonce VF`);
      const r = await (await fetch(`https://api.dailymotion.com/videos?search=${q}&fields=id,title,language&limit=8`)).json();
      const hit = (r.list || []).find((v) => v.language === "fr" && /bande[- ]annonce/i.test(v.title) && /\bvf\b|vostfr/i.test(v.title))
        || (r.list || []).find((v) => v.language === "fr" && /bande[- ]annonce/i.test(v.title));
      return hit ? { key: "dm:" + hit.id, name: hit.title, type: "Trailer", iso_639_1: "fr", published_at: year } : null;
    } catch { return null; }
  }
  async function trailerVF(m) {
    if (!m.tmdbId) return null;
    const kind = m.tmdbKind || (m.type === "series" ? "tv" : "movie");
    let vids = [];
    try { vids = vidList(await tget(`/${kind}/${m.tmdbId}/videos`, VID_LANGS)); } catch { return null; }
    if (!vids.length) { try { vids = vidList(await tget(`/${kind}/${m.tmdbId}/videos`, { language: "fr-FR" })); } catch {} }
    const best = (type) => { const l = vids.filter((v) => v.type === type); return l[0] || null; };
    const pick = best("Trailer") || best("Teaser") || null;
    // Aucune VF/VOSTFR chez TMDB : chercher une bande-annonce VF sur YouTube via le relais TVO
    if (!pick || vidRank(pick) > 1) { const vf = await ytTrailerVF(m); if (vf) return vf; const dm = await dmTrailerVF(m); if (dm) return dm; }
    return pick;
  }
  /** Adresse de lecture YouTube. Dans l'appli (iPhone, Android, Mac), on passe par une page relais https,
   *  sinon YouTube refuse la lecture (erreur 153 : adresse d'origine manquante). */
  function ytSrc(key, bg) {
    const k = encodeURIComponent(key);
    if (bg) return `https://mansstyle59.github.io/VOoTV/trailer/?v=${k}&bg=1&mute=1`;
    if (location.protocol === "https:" && !window.Capacitor?.isNativePlatform?.()) {
      return `https://www.youtube-nocookie.com/embed/${k}?autoplay=1&playsinline=1&rel=0&modestbranding=1&hl=fr&cc_lang_pref=fr&cc_load_policy=1` + (bg ? `&controls=0&loop=1&playlist=${k}` : "");
    }
    return `https://mansstyle59.github.io/VOoTV/trailer/?v=${k}${bg ? "&bg=1" : ""}`;
  }
  async function playTrailer(m) {
    const kind = m.tmdbKind || (m.type === "series" ? "tv" : "movie");
    const pick = await trailerVF(m);
    if (!pick) return toast("Pas de bande-annonce en français pour ce titre.");
    const box = document.createElement("div"); box.className = "tr-sheet";
    box.innerHTML = `<button class="tr-close" data-x aria-label="Fermer la bande-annonce"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round"><path d="M6 6l12 12M18 6 6 18"/></svg></button>
      <div class="tr-card"><div class="tr-top"><b>${esc(pick.name || "Bande-annonce")}</b></div>
      <div class="tr-frame"><iframe src="${esc(pick.key.startsWith("dm:") ? "https://www.dailymotion.com/embed/video/" + encodeURIComponent(pick.key.slice(3)) + "?autoplay=1" : ytSrc(pick.key))}"
        allow="autoplay; encrypted-media; picture-in-picture; fullscreen" allowfullscreen referrerpolicy="strict-origin-when-cross-origin"></iframe></div>
      <a class="tr-yt" href="${pick.key.startsWith("dm:") ? "https://www.dailymotion.com/video/" + encodeURIComponent(pick.key.slice(3)) : "https://www.youtube.com/watch?v=" + encodeURIComponent(pick.key)}" target="_blank" rel="noopener">Ça ne se lance pas ? Ouvrir la vidéo</a></div>`;
    document.body.appendChild(box);
    const close = () => { box.remove(); window.removeEventListener("popstate", close); };
    box.addEventListener("click", (e) => { if (e.target === box || e.target.closest("[data-x]")) close(); });
    window.addEventListener("popstate", close); // geste retour = fermer
  }

  // ------------------------------------------------------------------ appui long : menu d'options sur les cartes
  /** Menu façon Nuvio : fond sombre (image floutée), aperçu de la carte, titre, puis liste d'actions (icône à droite). */
  function actionSheet(title, actions, o = {}) {
    const box = document.createElement("div"); box.className = "nvm" + (o.image ? "" : " noimg");
    box.innerHTML = `${o.image ? `<img class="nvm-bg" src="${esc(o.image)}" alt="">` : ""}<div class="nvm-dim"></div>
      <div class="nvm-in">${o.image ? `<div class="nvm-card ${o.wide ? "wide" : ""}"><img src="${esc(o.image)}" alt="">${o.progress ? `<i class="nvm-bar" style="width:${Math.round(o.progress * 100)}%"></i>` : ""}</div>` : ""}
        <div class="nvm-t"><b>${esc(title)}</b>${o.sub ? `<small>${esc(o.sub)}</small>` : ""}</div>
        <div class="nvm-list">${actions.map((a2, i) => `<button class="nvm-btn ${a2.danger ? "danger" : ""}" data-a="${i}"><span>${esc(a2.label)}</span>${a2.icon || ""}</button>`).join("")}</div></div>`;
    document.body.appendChild(box);
    requestAnimationFrame(() => box.classList.add("on"));
    const close = () => { window.removeEventListener("popstate", close); box.classList.remove("on"); setTimeout(() => box.remove(), 180); };
    // Geste : glisser vers le bas pour fermer. Pendant le glissement le menu suit le doigt 1:1 (pas d'animation),
    // puis il se ferme (distance ou vitesse suffisante) ou revient (courbe rapide). Le fond s'estompe avec le doigt.
    (() => {
      const inn = box.querySelector(".nvm-in"); const EASE = "cubic-bezier(.32,.72,0,1)";
      let y0 = null, id = null, dy = 0, vel = 0, ly = 0, lt = 0, drag = false, swallow = false;
      box.addEventListener("pointerdown", (e) => { if (e.pointerType === "mouse" && e.button) return; y0 = e.clientY; id = e.pointerId; dy = 0; vel = 0; ly = e.clientY; lt = performance.now(); drag = false; });
      box.addEventListener("pointermove", (e) => {
        if (y0 == null || e.pointerId !== id) return;
        const d = e.clientY - y0;
        if (!drag) { if (d <= 8) return; drag = true; try { box.setPointerCapture(id); } catch (_) {} inn.style.transition = "none"; box.style.transition = "none"; }
        dy = d > 0 ? d : d * 0.15; // un peu de résistance si on remonte
        const now = performance.now(); if (now > lt) vel = 0.8 * vel + 0.2 * ((e.clientY - ly) / (now - lt)); ly = e.clientY; lt = now;
        inn.style.transform = `translateY(${dy}px)`; box.style.opacity = String(1 - Math.min(Math.max(dy, 0) / 320, 1) * 0.75);
      });
      const end = () => {
        if (y0 == null) return; const was = drag; y0 = null; drag = false;
        if (!was) return; swallow = true; setTimeout(() => (swallow = false), 60);
        if (dy > 110 || vel > 0.5) { // fermer : on repart dans le sens du geste
          inn.style.transition = `transform .18s ${EASE}`; inn.style.transform = "translateY(110vh)"; box.style.transition = "opacity .18s ease-out"; box.style.opacity = "0"; close();
        } else { // revenir vite
          inn.style.transition = `transform .3s ${EASE}`; inn.style.transform = ""; box.style.transition = "opacity .2s ease-out"; box.style.opacity = "";
          setTimeout(() => { inn.style.transition = ""; box.style.transition = ""; }, 320);
        }
      };
      box.addEventListener("pointerup", end); box.addEventListener("pointercancel", end);
      box.addEventListener("click", (e) => { if (swallow) { e.stopImmediatePropagation(); e.preventDefault(); } }, true);
    })();
    box.addEventListener("click", (e) => {
      const b2 = e.target.closest("[data-a]"); if (b2) { close(); actions[+b2.dataset.a].run(); return; }
      if (!e.target.closest(".nvm-list, .nvm-card")) close();
    });
    window.addEventListener("popstate", close);
  }
  function setProg(videoId, f) { const i = S.prog.findIndex((x) => x.videoId === videoId); if (i < 0) return; S.prog[i] = { ...S.prog[i], ...f(S.prog[i]), updatedAt: Date.now() }; saveProg(); }
  const I_INFO = `<svg viewBox="0 0 24 24" fill="currentColor"><circle cx="12" cy="12" r="10"/><path d="M12 10.5v6M12 7.2v.1" stroke="#16161c" stroke-width="2.4" stroke-linecap="round"/></svg>`;
  const I_RESTART = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M4 12a8 8 0 1 0 2.4-5.7"/><path d="M4 4v4.5h4.5"/></svg>`;
  const I_CHECKC = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9.5"/><path d="m8 12.3 2.8 2.7L16.2 9.5"/></svg>`;
  const I_PLUS = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><path d="M12 5v14M5 12h14"/></svg>`;
  const I_MINUS = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><path d="M5 12h14"/></svg>`;
  const I_SHARE = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3v12M7 8l5-5 5 5M5 14v5a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-5"/></svg>`;
  const I_TRASH = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"/></svg>`;
  const I_PLAY = `<svg viewBox="0 0 24 24" fill="currentColor"><path d="M7 4.5v15l13-7.5z"/></svg>`;
  function cardMenu(el) {
    const [kind, ref] = (el.dataset.menu || "").split("|");
    if (kind === "cont") {
      const x = S.prog.find((p) => p.videoId === ref); if (!x) return;
      const left = x.duration > 1 ? Math.max(1, Math.round((x.duration - x.position) / 60000)) : 0;
      actionSheet(x.name, [
        { label: "Voir les détails", icon: I_INFO, run: () => go(`#/title/${enc(x.type)}/${enc(x.metaId)}`) },
        { label: "Reprendre la lecture", icon: I_PLAY, run: () => go(`#/sources/${enc(x.type)}/${enc(x.metaId)}/${enc(x.videoId)}`) },
        { label: "Recommencer depuis le début", icon: I_RESTART, run: () => { setProg(x.videoId, () => ({ position: 0 })); go(`#/sources/${enc(x.type)}/${enc(x.metaId)}/${enc(x.videoId)}`); } },
        { label: "Marquer comme vu", icon: I_CHECKC, run: () => { setProg(x.videoId, (p) => ({ position: p.duration || 1, duration: p.duration || 1 })); toast("Marqué comme vu ✓"); route(); } },
        { label: "Supprimer", danger: true, icon: I_TRASH, run: () => { removeStarted(x.metaId); toast("Retiré ✓"); route(); } },
      ], { image: x.background || x.poster, wide: true, progress: x.duration > 1 ? x.position / x.duration : 0,
        sub: (x.season != null ? `Saison ${x.season} · Épisode ${x.episode}` : x.type === "series" ? "Série" : "Film") + (left ? ` · ${left} min restantes` : "") });
      return;
    }
    const [type, id] = (el.dataset.open || "").split("|"); if (!id) return;
    const name = el.getAttribute("aria-label") || "";
    const img = el.querySelector("img"); const src = img ? img.getAttribute("src") : null;
    const wide = !!el.closest(".lcard, .ncard, .land, .nv-saga, .sgcard, .ccard");
    const m = { id, type, name, poster: wide ? null : src, background: wide ? src : null };
    const acts = [];
    if (type === "movie" || type === "series") {
      // Dans Ma liste, « Retirer » enlève aussi un titre commencé (sinon il y resterait jusqu'à la fin)
      const pr = curHash() === "#/list" ? startedOf(S.lib.find((x) => x.id === id) || m) : null, has = inLib(id) || !!pr;
      acts.push({ label: has ? "Retirer de Ma liste" : "Ajouter à Ma liste", icon: has ? I_MINUS : I_PLUS, run: () => { if (!pr || inLib(id)) toggleLib(m); if (pr) removeStarted(pr.metaId); toast(inLib(id) ? "Ajouté à ta liste ✓" : removedText(id)); if (curHash() === "#/list" || curHash() === "#/" || curHash() === "") route(); } });
      if (type === "movie") {
        const seen = seenMovie(id);
        acts.push({ label: seen ? "Marquer comme non vu" : "Marquer comme vu", icon: I_CHECKC, run: () => {
          saveProgress({ videoId: id, metaId: id, type, name, poster: m.poster, background: m.background, season: null, episode: null, episodeTitle: null,
            position: seen ? 0 : 1, duration: 1, updatedAt: Date.now() }); toast(seen ? "Marqué non vu" : "Marqué comme vu ✓"); route(); } });
      }
    } else acts.push({ label: "Ouvrir", icon: I_PLAY, run: () => el.click() });
    acts.push({ label: "Partager", icon: I_SHARE, run: async () => { try { await navigator.share({ title: name, text: name + " — à regarder sur TVO" }); } catch { try { await navigator.clipboard.writeText(name); toast("Copié"); } catch {} } } });
    actionSheet(name, acts, { image: src, wide, sub: type === "series" ? "Série" : type === "movie" ? "Film" : "" });
  }
  (() => {
    let timer = null, startX = 0, startY = 0, fired = false;
    document.addEventListener("touchstart", (e) => {
      const el = e.target.closest("[data-menu], [data-open]"); if (!el || el.closest(".as-sheet, .nvm")) return;
      fired = false; startX = e.touches[0].clientX; startY = e.touches[0].clientY;
      timer = setTimeout(() => { fired = true; if (navigator.vibrate) navigator.vibrate(12); cardMenu(el); }, 480);
    }, { passive: true });
    document.addEventListener("touchmove", (e) => { if (timer && (Math.abs(e.touches[0].clientX - startX) > 10 || Math.abs(e.touches[0].clientY - startY) > 10)) { clearTimeout(timer); timer = null; } }, { passive: true });
    // Après un appui long, le clic de relâchement est avalé ; si iOS n'en envoie pas, on efface le drapeau tout de suite
    // (sinon le premier tap sur « Retirer / Ajouter » serait perdu et il faudrait toucher plusieurs fois).
    document.addEventListener("touchend", () => { clearTimeout(timer); timer = null; if (fired) setTimeout(() => { fired = false; }, 350); }, { passive: true });
    document.addEventListener("touchcancel", () => { clearTimeout(timer); timer = null; if (fired) setTimeout(() => { fired = false; }, 350); }, { passive: true });
    document.addEventListener("click", (e) => { if (fired) { fired = false; e.preventDefault(); e.stopImmediatePropagation(); } }, true);
    document.addEventListener("contextmenu", (e) => { const el = e.target.closest("[data-menu], [data-open]"); if (el) { e.preventDefault(); cardMenu(el); } });
  })();
  // ------------------------------------------------------------------ sagas et collections (TMDB)
  const COLLECTIONS = ["Toy Story", "Fast & Furious", "American Pie", "Harry Potter", "Star Wars", "Le Seigneur des anneaux", "Le Hobbit", "Indiana Jones",
    "Retour vers le futur", "Jurassic Park", "Pirates des Caraïbes", "Shrek", "L'Âge de glace", "Moi, moche et méchant", "Madagascar", "Kung Fu Panda", "Cars",
    "Le Monde de Nemo", "Les Indestructibles", "Dragons", "Hôtel Transylvanie", "Mission Impossible", "James Bond", "John Wick", "Matrix", "Terminator", "Alien",
    "Rocky", "Creed", "Rambo", "Die Hard", "L'Arme fatale", "Bad Boys", "Men in Black", "Taxi", "Les Visiteurs", "Astérix", "OSS 117", "Les Tuche",
    "Qu'est-ce qu'on a fait au Bon Dieu", "Les Bronzés", "La Grande Vadrouille", "Scary Movie", "Very Bad Trip", "Austin Powers", "Destination finale", "Saw",
    "Scream", "Conjuring", "Insidious", "Annabelle", "Hunger Games", "Twilight", "Divergente", "Le Labyrinthe", "Transformers", "X-Men", "Avengers", "Spider-Man",
    "Iron Man", "Captain America", "Thor", "Les Gardiens de la Galaxie", "Black Panther", "The Dark Knight", "Batman", "Jumanji", "La Planète des singes",
    "Kingsman", "Ocean's", "Mad Max", "Expendables", "Le Parrain", "Retour vers", "Shaun", "Paddington", "Le Livre de la jungle", "Toy", "Pitch Perfect",
    "Jason Bourne", "Taken", "Underworld", "Resident Evil", "Ghostbusters", "SOS Fantômes", "Sherlock Holmes", "Charlie et ses drôles de dames", "Rush Hour",
    "Equalizer", "Sonic", "Les Minions", "Les Schtroumpfs", "Garfield", "Cinquante nuances", "Bridget Jones", "Mamma Mia", "Night at the Museum", "La Nuit au musée",
    "Le Monde de Narnia", "Percy Jackson", "Les Animaux fantastiques", "Dune", "Avatar", "Godzilla", "King Kong", "Predator", "Tremors", "Paranormal Activity"];
  // Sagas rangées par catégorie (page « Sagas et collections »)
  const COL_CATS = [
    ["Super-héros", ["X-Men", "Avengers", "Spider-Man", "Iron Man", "Captain America", "Thor", "Les Gardiens de la Galaxie", "Black Panther", "The Dark Knight", "Batman", "Deadpool", "Ant-Man", "Superman", "Les 4 Fantastiques", "Venom", "Wolverine", "Hellboy"]],
    ["Animation et famille", ["Toy Story", "Shrek", "L'Âge de glace", "Moi, moche et méchant", "Madagascar", "Kung Fu Panda", "Cars", "Le Monde de Nemo", "Les Indestructibles", "Dragons", "Hôtel Transylvanie", "Paddington", "Le Livre de la jungle", "Sonic", "Les Minions", "Les Schtroumpfs", "Garfield", "Toy", "Shaun", "La Reine des neiges", "Vaiana", "Zootopie", "Monstres et Cie", "Le Roi lion", "Comme des bêtes", "Les Croods", "Rio", "Le Chat potté", "Spider-Verse", "Astérix", "Bob l'éponge", "Pokémon", "Cars", "Raiponce", "Ralph"]],
    ["Action", ["Fast & Furious", "Mission Impossible", "James Bond", "John Wick", "Die Hard", "L'Arme fatale", "Bad Boys", "Taxi", "Rambo", "Expendables", "Jason Bourne", "Taken", "Equalizer", "Rush Hour", "Kingsman", "Ocean's", "Le Transporteur", "Top Gun", "Nos jours heureux", "Sicario", "Hitman"]],
    ["Science-fiction", ["Star Wars", "Matrix", "Terminator", "Alien", "Predator", "Transformers", "La Planète des singes", "Dune", "Avatar", "Men in Black", "Jurassic Park", "Retour vers le futur", "Star Trek", "Godzilla", "King Kong", "Pacific Rim", "Mad Max", "Hunger Games", "Divergente", "Le Labyrinthe", "Tron", "RoboCop"]],
    ["Fantastique et aventure", ["Harry Potter", "Les Animaux fantastiques", "Le Seigneur des anneaux", "Le Hobbit", "Indiana Jones", "Pirates des Caraïbes", "Le Monde de Narnia", "Percy Jackson", "Jumanji", "La Nuit au musée", "Night at the Museum", "La Momie", "Benjamin Gates", "Twilight", "Underworld", "Ghostbusters", "SOS Fantômes", "Sherlock Holmes", "Tomb Raider", "Uncharted"]],
    ["Horreur", ["Conjuring", "Insidious", "Annabelle", "Saw", "Scream", "Destination finale", "Paranormal Activity", "Resident Evil", "Tremors", "Halloween", "Vendredi 13", "Les Griffes de la nuit", "Chucky", "La Nonne", "Sinister", "American Nightmare", "Evil Dead", "Ça", "Le Projet Blair Witch", "Massacre à la tronçonneuse"]],
    ["Comédie", ["American Pie", "Very Bad Trip", "Scary Movie", "Austin Powers", "Pitch Perfect", "Charlie et ses drôles de dames", "Bridget Jones", "Mamma Mia", "Cinquante nuances", "Mon beau-père et moi", "Ted", "Zoolander", "Hot Shots", "Y a-t-il un flic", "Jackass", "Bad Moms"]],
    ["Cinéma français", ["Les Visiteurs", "Astérix", "OSS 117", "Les Tuche", "Qu'est-ce qu'on a fait au Bon Dieu", "Les Bronzés", "La Grande Vadrouille", "Taxi", "Bienvenue chez les Ch'tis", "Le Gendarme", "Fantômas", "Les Profs", "Babysitting", "Camping", "Le Dîner de cons", "La Cage aux folles", "Les Couloirs du temps", "Brice de Nice", "Les Bodin's", "Le Corniaud"]],
    ["Drame et légendes", ["Le Parrain", "Rocky", "Creed", "Mad Max", "Les Dents de la mer", "L'Exorciste", "Rambo", "Scarface", "Ip Man", "Kill Bill", "Le Prince d'Égypte", "La Ligne verte"]],
  ];
  // Sagas supplémentaires (noms français et anglais, pour que la recherche TMDB les trouve)
  const COL_MORE = {
    "Super-héros": ["Les Avengers", "Doctor Strange", "Les Gardiens", "Thor", "Hulk", "Captain Marvel", "Spider-Man (Raimi)", "The Amazing Spider-Man", "Man of Steel", "Wonder Woman", "Aquaman", "Shazam", "Justice League", "Suicide Squad", "Blade", "Ghost Rider", "Kick-Ass", "The Crow", "Les Nouveaux Mutants", "Hellboy", "Watchmen", "Spawn", "The Punisher", "Daredevil", "Teenage Mutant Ninja Turtles", "Tortues Ninja", "Incassable", "Unbreakable", "Le Frelon vert", "Les Indestructibles"],
    "Animation et famille": ["Les Trolls", "Trolls", "Le Petit Prince", "Mia et le lion blanc", "Babe", "Stuart Little", "Alvin et les Chipmunks", "Scooby-Doo", "Les Pingouins de Madagascar", "Monstres contre Aliens", "Turbo", "Baby Boss", "Boss Baby", "Les Mondes de Ralph", "Wreck-It Ralph", "Lilo & Stitch", "Mulan", "Aladdin", "La Belle et la Bête", "La Petite Sirène", "Pocahontas", "Le Bossu de Notre-Dame", "Bambi", "Peter Pan", "Les 101 Dalmatiens", "Cendrillon", "Rox et Rouky", "La Belle et le Clochard", "Winnie l'ourson", "Tarzan", "Kirikou", "Ernest et Célestine", "Mune", "Arthur et les Minimoys", "Le Petit Nicolas", "Ducobu", "Les Aristochats", "Bernard et Bianca", "Planes", "Sing", "Tous en scène", "Le Grinch", "Les Mondes de Ralph", "Les Bad Guys", "Hotel Transylvania", "Ice Age", "Despicable Me", "Finding Nemo", "Monsters, Inc.", "Frozen", "Moana", "Zootopia", "How to Train Your Dragon", "Les Mitchell", "Barbie", "Totoro", "Ghibli", "Detective Conan", "Dragon Ball", "One Piece", "Naruto", "Digimon", "Yu-Gi-Oh", "Mickey", "Tom et Jerry", "Les Looney Tunes", "Space Jam", "Bienvenue chez les Robinson", "Volt", "Le Roi lion", "Petit Ours brun", "Pat' Patrouille", "PAW Patrol", "Peppa Pig", "Les Lapins crétins", "Gaston Lagaffe", "Le Petit Spirou", "Lucky Luke", "Les Daltons", "Tintin", "Boule et Bill", "Marsupilami", "Belle et Sébastien", "Spirit", "Air Bud", "Beethoven", "Lassie", "Free Willy", "Flicka", "Docteur Dolittle", "Chérie, j'ai rétréci les gosses", "Maman, j'ai raté l'avion", "Home Alone", "Mary Poppins", "Charlie et la Chocolaterie", "Les Goonies", "E.T.", "Bébé Boss", "Ninjago", "LEGO", "La Grande Aventure Lego", "Les Muppets", "Les Tortues Ninja"],
    "Action": ["Mission: Impossible", "007", "Le Transporteur", "Crank", "The Raid", "Ong-bak", "Kill Bill", "Machete", "Sin City", "Universal Soldier", "Bloodsport", "Double Impact", "Speed", "Point Break", "Le Flic de Beverly Hills", "Beverly Hills Cop", "48 heures", "Police Academy", "Robocop", "Commando", "Missing in Action", "Delta Force", "Under Siege", "Piège en haute mer", "Olympus Has Fallen", "La Chute de la Maison-Blanche", "Jack Reacher", "Jack Ryan", "The Mechanic", "Le Flingueur", "Sniper", "Shooter", "Fast and Furious", "Need for Speed", "Triple X", "xXx", "Death Race", "Course à la mort", "The Raid", "Tyler Rake", "Extraction", "Nobody", "Atomic Blonde", "Lucy", "Banlieue 13", "District 13", "Yamakasi", "Largo Winch", "Les Rivières pourpres", "Ip Man", "Il était une fois en Chine", "Police Story", "Rush Hour", "Shanghai Kid", "Le Pacte des loups", "Top Gun", "Gladiator", "300", "Le Choc des Titans", "Immortals", "Conan", "Highlander", "Les Mercenaires"],
    "Science-fiction": ["Star Wars", "Star Trek", "Alien vs. Predator", "Riddick", "Pitch Black", "Cube", "The Purge", "American Nightmare", "Independence Day", "Le Jour d'après", "Cloverfield", "Blade Runner", "Total Recall", "Starship Troopers", "Les Chroniques de Riddick", "Le Cinquième Élément", "Tron", "Akira", "Ghost in the Shell", "Gattaca", "Le Labyrinthe", "The Maze Runner", "Ender", "Pacific Rim", "Real Steel", "War of the Worlds", "La Guerre des mondes", "Mad Max", "Planet of the Apes", "Jurassic World", "Back to the Future", "Men in Black", "Évolution", "Les Gremlins", "Gremlins", "Critters", "Species", "La Mutante", "The Fly", "La Mouche", "Escape from New York", "New York 1997", "Le Mans", "Interstellar", "Avatar", "Dune", "Fondation", "Rebel Moon", "Elysium", "District 9", "Oblivion", "Edge of Tomorrow", "Looper", "Divergent", "The Hunger Games", "Twilight Zone", "Halo", "Doom", "Mortal Kombat", "Street Fighter", "Resident Evil", "Silent Hill", "Monster Hunter", "Tomb Raider", "Prince of Persia", "Warcraft", "Assassin's Creed", "Sonic", "Super Mario", "Pokémon Détective Pikachu"],
    "Fantastique et aventure": ["Le Monde de Narnia", "Narnia", "Le Hobbit", "Lord of the Rings", "Harry Potter", "Fantastic Beasts", "Les Chroniques de Spiderwick", "La Boussole d'or", "Eragon", "Percy Jackson", "Le Choc des Titans", "La Colère des Titans", "Les Aventures de Tintin", "Indiana Jones", "Allan Quatermain", "À la poursuite du diamant vert", "Romancing the Stone", "Le Retour de la momie", "The Mummy", "Le Roi Scorpion", "The Scorpion King", "Van Helsing", "Hansel et Gretel", "Blanche-Neige et le Chasseur", "Maléfique", "Maleficent", "Alice au pays des merveilles", "Le Magicien d'Oz", "Le Livre de la jungle", "Pirates of the Caribbean", "Sinbad", "Le Voyage au centre de la Terre", "Journey to the Center of the Earth", "Night at the Museum", "Benjamin Gates", "National Treasure", "Jumanji", "Zathura", "L'Histoire sans fin", "The NeverEnding Story", "Labyrinthe", "Willow", "Dark Crystal", "Donjons et Dragons", "Dungeons & Dragons", "Warcraft", "Highlander", "Sherlock Holmes", "Les Trois Mousquetaires", "Robin des Bois", "Le Masque de Zorro", "Zorro", "Les Visiteurs", "Twilight", "Underworld", "Van Helsing", "Blade", "Hocus Pocus", "Ghostbusters", "Gremlins", "Beetlejuice", "La Famille Addams", "The Addams Family", "Casper", "Le Seigneur des anneaux"],
    "Horreur": ["Halloween", "Friday the 13th", "Vendredi 13", "A Nightmare on Elm Street", "Freddy", "Child's Play", "Chucky", "Hellraiser", "Candyman", "Jeepers Creepers", "Wrong Turn", "Détour mortel", "The Hills Have Eyes", "La colline a des yeux", "The Texas Chainsaw Massacre", "Massacre à la tronçonneuse", "Leatherface", "The Ring", "Le Cercle", "The Grudge", "Rec", "[REC]", "28 jours plus tard", "28 Days Later", "Evil Dead", "Ouija", "The Purge", "Insidious", "Sinister", "The Conjuring", "The Nun", "Annabelle", "Hostel", "Final Destination", "Saw", "Scream", "I Know What You Did Last Summer", "Souviens-toi... l'été dernier", "Urban Legend", "Les Dents de la mer", "Jaws", "Piranha", "Anaconda", "Lake Placid", "Tremors", "The Descent", "Underworld", "Les Ruines", "Ça", "It", "Smile", "Terrifier", "Megan", "M3GAN", "Le Village des damnés", "The Omen", "La Malédiction", "The Exorcist", "L'Exorciste", "Poltergeist", "Amityville", "Paranormal Activity", "The Blair Witch", "Saw", "Cube", "The Strangers", "Don't Breathe", "Happy Birthdead", "Happy Death Day", "Fear Street", "Zombieland", "Resident Evil", "Silent Hill", "Alien", "Predator", "Pumpkinhead", "Leprechaun", "Wishmaster", "Puppet Master", "Phantasm", "Les Démons du maïs", "Children of the Corn", "Le Loup-garou", "Hurlements", "The Howling", "Dracula", "Frankenstein", "La Momie"],
    "Comédie": ["American Pie", "The Hangover", "Very Bad Trip", "Scary Movie", "Austin Powers", "Meet the Parents", "Mon beau-père et moi", "Mes beaux-parents et moi", "Night at the Museum", "Ace Ventura", "Dumb and Dumber", "Dumb & Dumber", "Jackass", "Hot Shots!", "Y a-t-il un flic pour sauver", "The Naked Gun", "Y a-t-il un pilote dans l'avion", "Airplane!", "Police Academy", "Les Valeurs de la famille Addams", "Wayne's World", "Bill & Ted", "Harold et Kumar", "Harold & Kumar", "Les Femmes de ses rêves", "Mean Girls", "Lolita malgré moi", "Legally Blonde", "La Revanche d'une blonde", "Pitch Perfect", "Magic Mike", "Bad Teacher", "Horrible Bosses", "Comment tuer son boss", "Daddy's Home", "Very Bad Dads", "Grown Ups", "Copains pour toujours", "Ted", "Zoolander", "Anchorman", "Présentateur vedette", "Night School", "Neighbors", "Nos pires voisins", "22 Jump Street", "21 Jump Street", "Sister Act", "Mrs. Doubtfire", "Madame Doubtfire", "Nutty Professor", "Le Professeur foldingue", "Big Mamma", "Big Momma's House", "Taxi", "Bad Moms", "Sexy Dance", "Step Up", "Barbershop", "Friday", "Cheaper by the Dozen", "Treize à la douzaine", "The Pink Panther", "La Panthère rose", "Le Retour de la Panthère rose", "Shanghai Noon", "Kevin Hart", "Ride Along", "Mise à l'épreuve", "Bridget Jones", "Love Actually", "Mamma Mia!", "Les Profs", "Babysitting", "Les Tuche"],
    "Cinéma français": ["Les Visiteurs", "Astérix et Obélix", "OSS 117", "Les Tuche", "Qu'est-ce qu'on a fait au Bon Dieu", "Les Bronzés", "Le Gendarme de Saint-Tropez", "Fantômas", "Bienvenue chez les Ch'tis", "Les Profs", "Babysitting", "Camping", "Le Dîner de cons", "La Cage aux folles", "Brice de Nice", "Les Bodin's", "Taxi", "Les Petits Mouchoirs", "Les Choristes", "La Septième Compagnie", "La 7e Compagnie", "Les Sous-doués", "Le Grand Blond", "L'Aile ou la Cuisse", "Rabbi Jacob", "La Chèvre", "Les Compères", "Les Fugitifs", "Les Ripoux", "Les Spécialistes", "Les Bronzés font du ski", "Le Père Noël est une ordure", "Les Aventures de Rabbi Jacob", "Le Corniaud", "Les Barbouzes", "Les Tontons flingueurs", "Angélique", "Fanfan la Tulipe", "Don Camillo", "Le Gendarme", "Mais qui a tué Pamela Rose", "Les Trois Frères", "Didier", "La Vérité si je mens", "Le Prénom", "Les Infidèles", "Intouchables", "Alad'2", "Aladin", "Le Sens de la fête", "Les Naufragés", "Retour chez ma mère", "Mon curé chez les nudistes", "Les Kaïra", "Les Seigneurs", "Les Barons", "Hibou", "Neuilly sa mère", "Ducobu", "Le Petit Nicolas", "Arthur", "Belle et Sébastien", "Largo Winch", "Les Rivières pourpres", "Banlieue 13", "Yamakasi", "Les Trois Mousquetaires", "Kaamelott", "Astérix", "Gaston Lagaffe", "Boule et Bill", "Les Schtroumpfs", "Lucky Luke", "Marsupilami", "Spirou", "Mesrine", "Nos jours heureux", "Prête-moi ta main", "Les Couloirs du temps"],
    "Drame et légendes": ["Le Parrain", "The Godfather", "Rocky", "Creed", "Rambo", "Scarface", "Ip Man", "Kill Bill", "Before Sunrise", "Trilogie Before", "Trois Couleurs", "Trois couleurs", "Le Seigneur des anneaux", "Retour vers le futur", "Toy Story", "Les Dents de la mer", "L'Exorciste", "Le Silence des agneaux", "Hannibal", "Hannibal Lecter", "Wall Street", "Ocean's", "Les Évadés", "La Ligne verte", "Forrest Gump", "Titanic", "Gladiator", "Braveheart", "Le Dernier des Mohicans", "Il était une fois", "Once Upon a Time", "Dollars", "Trilogie du dollar", "Le Bon, la Brute et le Truand", "Mad Max", "Les Affranchis", "Heat", "Le Prince d'Égypte", "Rain Man", "Karaté Kid", "The Karate Kid", "Cobra Kai", "Mean Streets", "La Planète des singes", "Bourne", "The Bourne", "John Wick", "Les Sept Mercenaires", "Les Douze Salopards", "La Grande Évasion", "Le Pont de la rivière Kwaï", "Le Dernier Samouraï", "Kingdom of Heaven", "Troie", "Alexandre", "Spartacus", "Ben-Hur", "Le Mépris", "Les Misérables", "Le Comte de Monte-Cristo", "Jean de Florette", "Manon des sources", "Marius", "La Gloire de mon père", "Le Château de ma mère", "Pagnol", "Cyrano"],
  };
  Object.entries(COL_MORE).forEach(([k, l]) => { const c = COL_CATS.find(([n]) => n === k); if (c) l.forEach((q) => { if (!c[1].includes(q)) c[1].push(q); }); });
  // Sagas encore sans catégorie : on les range
  [["Retour vers", "Science-fiction"], ["Night at the Museum", "Fantastique et aventure"], ["Shaun", "Animation et famille"], ["Kingsman", "Action"], ["Ghostbusters", "Fantastique et aventure"], ["Charlie et ses drôles de dames", "Comédie"]]
    .forEach(([q, k]) => { const c = COL_CATS.find(([n]) => n === k); if (c && !COL_CATS.some(([, l]) => l.includes(q))) c[1].push(q); });
  const colCat = (q) => (COL_CATS.find(([, l]) => l.includes(q)) || ["Autres"])[0];
  COL_CATS.forEach(([, l]) => l.forEach((q) => { if (!COLLECTIONS.includes(q)) COLLECTIONS.push(q); }));
  // Sagas où au moins un film est classé « G » (même liste que la télé, Tmdb.kt) ; les films au-dessus de 8 ans en sont retirés
  const KIDS_SAGAS = ["Toy Story", "Cars", "Le Roi lion", "Le Monde de Nemo", "Monstres et Cie", "Le Livre de la jungle", "Aladdin", "La Petite Sirène", "La Belle et la Bête",
        "Les 101 Dalmatiens", "Winnie l'ourson", "La Fée Clochette", "Rio", "Mulan", "Bambi", "Cendrillon", "Peter Pan", "La Belle et le Clochard", "Rox et Rouky", "Les Aventures de Bernard et Bianca",
        "Pocahontas", "Tarzan", "Frère des ours", "Kuzco", "Dingo et Max", "Chicken Run", "Wallace et Gromit", "Pat' Patrouille", "Pokémon", "Astérix", "Babe", "Les Muppets", "Le Petit Dinosaure", "Belle et Sébastien"];
  /** Sagas du profil Kids : seulement celles qui gardent au moins un film pour les 0-8 ans. Gardées 7 jours. */
  async function kidsSagas(onUpdate) {
    const c = LS.get("kids_sagas_1", { t: 0, list: [] });
    if (c.list.length) onUpdate(c.list);
    if (Date.now() - c.t < 7 * 864e5) return;
    let failed = false;
    const found = await Promise.all(KIDS_SAGAS.map(async (q) => {
      try {
        const o = ((await tget("/search/collection", { query: q })).results || []).find((x) => x.poster_path && x.backdrop_path); if (!o) return null;
        const d = await tget(`/collection/${o.id}`);
        const r = await kidsSort((d.parts || []).filter((p) => p.poster_path).map((p) => tpreview(p, "movie"))); if (r.missed) failed = true;
        return r.ok.length ? { id: o.id, n: o.name, b: timg(o.backdrop_path, "w780"), q, cat: "Animation et famille" } : null;
      } catch { failed = true; return null; }
    }));
    const seen = new Set(), list = found.filter((x) => x && !seen.has(x.id) && seen.add(x.id));
    if (!list.length) return;
    if (!failed) LS.set("kids_sagas_1", { t: Date.now(), list });
    onUpdate(list);
  }
  let COLS = LS.get("collections", { t: 0, list: [], q: {} });
  function colCard(c) {
    return `<a class="colcard" href="#/collection/${c.id}"><span class="cimg">${c.b ? `<img src="${esc(c.b)}" alt="" loading="lazy" decoding="async">` : ""}</span>
      <span class="cshade"></span><b>${esc(c.n.replace(/\s*[-–]\s*(Saga|Collection)$/i, "").replace(/^(Saga|Collection)\s+/i, ""))}</b></a>`;
  }
  async function loadCollections(onUpdate, kidsOnly) {
    if (kidsOnly) return kidsSagas(onUpdate);
    if (Date.now() - COLS.t > 7 * 864e5 || COLS.v !== 2) COLS = { v: 2, t: Date.now(), list: [], q: {} };
    const pick = () => COLS.list;
    if (COLS.list.length) onUpdate(pick());
    const todo = COLLECTIONS.filter((q) => !(q in COLS.q));
    let i = 0, changed = false;
    const worker = async () => {
      while (i < todo.length) {
        const q = todo[i++];
        try {
          const d = await tget("/search/collection", { query: q });
          const norm = (t) => t.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "");
          const STOP = new Set(["les", "le", "la", "l", "de", "des", "du", "et", "the", "of", "a", "un", "une", "et", "en", "au", "aux", "pour", "chez", "qui", "est", "ce", "on"]);
          const key = norm(q).split(/[^a-z0-9]+/).filter((w) => w.length >= 2 && !STOP.has(w)).sort((x, y) => y.length - x.length)[0] || norm(q);
          const res = (d.results || []).filter((r) => norm(r.name || "").includes(key)).slice(0, 3);
          COLS.q[q] = res.map((r) => r.id);
          res.forEach((r) => { if (r.backdrop_path && !COLS.list.some((c) => c.id === r.id)) { COLS.list.push({ id: r.id, n: r.name, b: timg(r.backdrop_path, "w780"), q }); changed = true; } });
        } catch { COLS.q[q] = []; }
        if (++done % 30 === 0 && changed) { LS.set("collections", COLS); onUpdate(pick()); } // la page se remplit au fur et à mesure
      }
    };
    let done = 0;
    await Promise.all([worker(), worker(), worker(), worker(), worker(), worker()]);
    if (changed || todo.length) { LS.set("collections", COLS); onUpdate(pick()); }
  }
  function screenCollections(a) {
    const kidsOnly = a === "kids" || !!(S.profile && S.profile.kids);
    setTabs("discover");
    const st = { cat: sessionStorage.getItem("tvo.colcat") || "Tout" };
    app.innerHTML = header(kidsOnly ? "Sagas pour enfants" : "Sagas et collections", `<button class="icon-btn" onclick="history.back()" aria-label="Retour">${ICON.back}</button>`)
      + `<div class="colamb" id="colamb" aria-hidden="true"></div><div class="pad"><input class="field" id="cq" type="search" placeholder="Chercher une saga" autocomplete="off" enterkeyhint="search"></div>
      <div class="chips colcats" id="cc"></div><div id="cg"><div class="empty small">Chargement des sagas…</div></div>`;
    { const h = $(".header"); if (h) app.style.setProperty("--hh", h.offsetHeight + "px"); }
    let all = [];
    const tidy = (n) => n.replace(/\s*[-–]\s*(Saga|Collection)$/i, "").replace(/^(Saga|Collection)\s+/i, "");
    const draw = () => {
      const q = $("#cq").value.trim().toLowerCase();
      const list = all.filter((c) => !q || c.n.toLowerCase().includes(q));
      const groups = []; list.forEach((c) => { const k = c.cat || (c.q ? colCat(c.q) : "Autres"); let g = groups.find((x) => x[0] === k); if (!g) groups.push(g = [k, []]); g[1].push(c); });
      groups.sort((x, y) => { const ix = COL_CATS.findIndex(([k]) => k === x[0]), iy = COL_CATS.findIndex(([k]) => k === y[0]); return (ix < 0 ? 99 : ix) - (iy < 0 ? 99 : iy); });
      groups.forEach((g) => g[1].sort((a, b) => tidy(a.n).localeCompare(tidy(b.n), "fr")));
      const cats = ["Tout", ...groups.map(([k]) => k)];
      if (!cats.includes(st.cat)) st.cat = "Tout";
      $("#cc").innerHTML = cats.map((k) => `<button class="chip ${st.cat === k ? "on" : ""}" data-cc="${esc(k)}">${esc(k)}${k === "Tout" ? ` <small>${list.length}</small>` : ` <small>${(groups.find((g) => g[0] === k) || [0, []])[1].length}</small>`}</button>`).join("");
      $("#cc").querySelectorAll("[data-cc]").forEach((b) => b.addEventListener("click", () => { st.cat = b.dataset.cc; sessionStorage.setItem("tvo.colcat", st.cat); draw(); window.scrollTo(0, 0); }));
      if (!list.length) { $("#cg").innerHTML = `<div class="empty small">${all.length ? "Aucune saga trouvée. Essaie un autre nom." : "Chargement des sagas…"}</div>`; return; }
      // « Tout » : une rangée par catégorie (avec « Voir tout ») ; une catégorie : toutes ses sagas en grille
      $("#cg").innerHTML = st.cat === "Tout" && !q
        ? groups.map(([k, l]) => `<section class="section"><h2 class="section-title"><span class="st">${esc(k)} <small class="muted">${l.length}</small></span><a href="#" data-cat="${esc(k)}">Voir tout ›</a></h2><div class="row colrow">${l.map(colCard).join("")}</div></section>`).join("")
        : `<div class="colgrid pad">${(st.cat === "Tout" ? list : (groups.find((g) => g[0] === st.cat) || [0, []])[1]).map(colCard).join("")}</div>`;
      $("#cg").querySelectorAll("[data-cat]").forEach((b) => b.addEventListener("click", (e) => { e.preventDefault(); st.cat = b.dataset.cat; sessionStorage.setItem("tvo.colcat", st.cat); draw(); window.scrollTo(0, 0); }));
    };
    $("#cq").addEventListener("input", () => {
      draw(); clearTimeout(screenCollections.t);
      const q = $("#cq").value.trim(); if (q.length < 3 || kidsOnly) return;
      screenCollections.t = setTimeout(async () => {
        try { const d = await tget("/search/collection", { query: q });
          (d.results || []).forEach((r) => { if (r.backdrop_path && !all.some((c) => c.id === r.id)) all.push({ id: r.id, n: r.name, b: timg(r.backdrop_path, "w780"), cat: "Résultats de recherche" }); });
          draw(); } catch {}
      }, 400);
    });
    loadCollections((l) => { all = [...l]; draw(); const am = $("#colamb"); if (am && !am.firstChild) { const withImg = all.filter((c) => c.b); if (withImg.length) am.innerHTML = `<img src="${esc(withImg[Math.floor(Math.random() * withImg.length)].b)}" alt="">`; } }, kidsOnly);
  }
  async function screenCollection(id) {
    setTabs("discover");
    const back = `<button class="icon-btn" onclick="history.back()" aria-label="Retour">${ICON.back}</button>`;
    app.innerHTML = header("", back) + `<div class="empty">Chargement…</div>`;
    let d; try { d = await tget(`/collection/${id}`); } catch { d = null; }
    if (!d || !d.parts) { app.querySelector(".empty").textContent = "Saga introuvable."; return; }
    let parts = d.parts.filter((p) => p.poster_path).sort((a, b) => (a.release_date || "9999").localeCompare(b.release_date || "9999"));
    let list = parts.map((o) => tpreview(o, "movie"));
    if (kidsNow()) { list = await filterKids(list); const ok = new Set(list.map((m) => m.id)); parts = parts.filter((p) => ok.has("tmdb:movie:" + p.id)); }
    const years = parts.map((p) => (p.release_date || "").slice(0, 4)).filter(Boolean);
    const bgPath = d.backdrop_path || (d.parts.find((p) => p.backdrop_path) || {}).backdrop_path;
    const span = years.length ? (years[0] === years[years.length - 1] ? years[0] : `${years[0]} – ${years[years.length - 1]}`) : "";
    app.innerHTML = header("", back) + pageHero({ eyebrow: "Saga", name: d.name.replace(/\s*[-–]\s*(Saga|Collection)$/i, ""), meta: [nbT(list.length, "film", "films"), span].filter(Boolean).join(" · "), bg: bgPath ? timg(bgPath, "w1280") : "", color: "#7a4a12" })
      + `${d.overview ? `<p class="pad desc" style="margin-top:12px">${esc(d.overview)}</p>` : ""}
      ${list.length > 1 ? `<div class="chips pad coll-sort" id="cs"><button class="chip on" data-s="asc">Ordre de sortie</button><button class="chip" data-s="desc">Récents</button><button class="chip" data-s="top">Mieux notés</button></div>` : ""}
      <div class="grid" id="cgr"></div>`;
    { const h = $(".header"); if (h) app.style.setProperty("--hh", h.offsetHeight + "px"); }
    const drawC = (o) => { $("#cgr").innerHTML = (o === "desc" ? [...list].reverse() : o === "top" ? [...list].sort((a, b) => (parseFloat(b.imdbRating) || 0) - (parseFloat(a.imdbRating) || 0)) : list).map(portraitHTML).join(""); };
    if ($("#cs")) $("#cs").addEventListener("click", (e) => { const b = e.target.closest("[data-s]"); if (!b) return; document.querySelectorAll("#cs .chip").forEach((c) => c.classList.toggle("on", c === b)); drawC(b.dataset.s); });
    drawC("asc");
  }

  /** Nombre de titres dans la grande affiche du haut (décision de Denis, 29/12/2026) ; pareil sur la télé (HERO_MAX). */
  const HERO_MAX = 6;
  function renderHero(el, list) {
    const items = list.slice(0, HERO_MAX);
    let i = 0, timer;
    const draw = () => {
      const m = items[i];
      el.innerHTML = `<div class="hero3">
        <img class="art" src="${esc(m.background || m.poster)}" alt="">
        <div class="shade"></div>
        <div class="info">
          ${m.logo ? `<img class="hlogo" src="${esc(m.logo)}" alt="${esc(m.name)}" onerror="this.outerHTML='<h2>${esc(m.name).replace(/'/g, "")}</h2>'">` : `<h2>${esc(m.name)}</h2>`}
          <div class="hmeta">${m.imdbRating ? `<span class="ybadge">★ ${esc(m.imdbRating)}</span>` : ""}${m.releaseInfo ? `<span>${esc(m.releaseInfo)}</span>` : ""}${m.genres && m.genres[0] ? `<span>${esc(genreLabel(m.genres[0]))}</span>` : ""}</div>
          ${m.description ? `<p>${esc(m.description)}</p>` : ""}
          <div class="actions">
            <button class="btn blue" data-open="${esc(m.type)}|${esc(m.id)}">${ICON.play} Regarder</button>
            <button class="btn outline" id="heroList">${inLib(m.id) ? ICON.check : ICON.plus} Ma liste</button>
          </div>
          <div class="dots">${items.map((x, k) => `<button class="${k === i ? "on" : ""}" data-k="${k}" aria-label="${esc(x.name)}"></button>`).join("")}</div>
        </div></div>`;
      $("#heroList").addEventListener("click", (e) => {
        toggleLib(m); e.currentTarget.innerHTML = (inLib(m.id) ? ICON.check : ICON.plus) + " Ma liste";
        toast(inLib(m.id) ? "Ajouté à ta liste" : "Retiré de ta liste");
      });
      el.querySelectorAll("[data-k]").forEach((b) => b.addEventListener("click", () => { i = Number(b.dataset.k); restart(); draw(); }));
    };
    let x0 = null;
    el.ontouchstart = (e) => (x0 = e.touches[0].clientX);
    el.ontouchend = (e) => { if (x0 == null) return; const dx = e.changedTouches[0].clientX - x0; if (Math.abs(dx) > 50) { i = (i + (dx < 0 ? 1 : items.length - 1)) % items.length; restart(); draw(); } x0 = null; };
    const restart = () => { clearInterval(timer); timer = setInterval(() => { if (!document.body.contains(el)) return clearInterval(timer); i = (i + 1) % items.length; draw(); }, 8000); };
    draw(); restart();
  }

  /**
   * Page d'un acteur ou d'une actrice. Téléphone : portrait et repères en haut, tout se suit.
   * Ordinateur : portrait, repères et biographie dans une colonne fixe à gauche, films à droite.
   */
  async function screenPerson(id) {
    setTabs(null);
    const top = header("", `<button class="icon-btn" onclick="history.back()" aria-label="Retour">${ICON.back}</button>`), at = curHash();
    app.innerHTML = top + `<div class="empty">Chargement…</div>`;
    let p; try { p = await tmdbPerson(id); } catch { p = null; }
    if (curHash() !== at) return; // page déjà quittée
    if (!p || !p.name) {
      app.innerHTML = top + `<div class="empty"><h2>Cette page ne s'ouvre pas</h2><p>Vérifie ta connexion, puis réessaie.</p><button class="btn primary" id="perRetry">Réessayer</button></div>`;
      $("#perRetry").addEventListener("click", () => screenPerson(id)); return;
    }
    const seen = (m) => m.type === "movie" && seenMovie(m.id), nOf = (t) => p.works.filter((w) => w.type === t).length, nSeen = p.works.filter(seen).length, nDir = p.works.filter((w) => p.directed.has(w.id)).length;
    const pl = (n, t) => (n ? `${n} ${t}${n > 1 ? "s" : ""}` : "");
    const yr = (w) => Number(String(w.releaseInfo || "").slice(0, 4)) || 0;
    const role = (m) => p.roles.get(m.id) || (p.directed.has(m.id) ? "Réalisation" : "");
    const wide = (m) => { const sub = [m.when || yr(m) || "", role(m)].filter(Boolean).join(" · "), img = m.background || m.poster;
      return `<button class="mlb per-w" data-open="${esc(m.type)}|${esc(m.id)}" aria-label="${esc(m.name)}, ${esc(sub)}"><span class="mli"><span class="mlf">${esc(m.name)}</span>${img ? `<img src="${esc(img)}" alt="" loading="lazy" decoding="async" onerror="this.remove()">` : ""}${seen(m) ? '<span class="mlv">✓ Vu</span>' : ""}</span><b>${esc(m.name)}</b><small>${esc(sub)}</small></button>`; };
    const tall = (m) => portraitHTML(m).replace(/<\/button>$/, `<span class="per-sub">${[yr(m) || "", role(m)].filter(Boolean).map(esc).join(" · ")}</span></button>`);
    const sec = (t, html, cls = "") => `<section class="per-sec ${cls}"><h2>${t}</h2><div class="per-row">${html}</div></section>`;
    const pool = (() => { const l = p.knownFor.length ? p.knownFor : p.works, n = l.filter((m) => !seen(m)); return n.length ? n : l; })();
    app.innerHTML = `<div class="per">
      <div class="per-bg" aria-hidden="true">${p.backdrop ? `<img src="${esc(p.backdrop.replace(/\/w\d+\//, "/w1280/"))}" alt="" onerror="this.remove()">` : ""}</div>${top}
      <div class="per-side"><button class="per-back" id="perBack">${ICON.back}Retour</button>
        <div class="per-id"><span class="per-ph">${FACE_SVG}${p.photo ? `<img src="${esc(p.photo)}" alt="Portrait de ${esc(p.name)}" onerror="this.remove()">` : ""}</span>
          <div class="per-tx">${p.job ? `<span class="per-job">${esc(p.job)}</span>` : ""}<h1>${esc(p.name)}</h1><p class="per-facts">${p.facts.map((f) => `<span>${esc(f)}</span>`).join("")}</p></div></div>
        <p class="per-n">${[pl(nOf("movie"), "film"), pl(nOf("series"), "série"), nSeen ? `${nSeen} déjà vu${nSeen > 1 ? "s" : ""}` : ""].filter(Boolean).join(" · ")}</p>
        ${pool.length ? `<button class="btn primary per-rand" id="perRand">Au hasard</button>` : ""}
        ${p.bio ? `<div class="per-bio"><p class="clamp" id="perBio">${esc(p.bio)}</p><button id="perMore" aria-expanded="false" aria-controls="perBio">Lire la suite</button></div>` : ""}
      </div>
      <div class="per-main">
        ${p.knownFor.length >= 3 ? sec("Connu pour", p.knownFor.map(wide).join("")) : ""}
        ${p.soon.length ? sec("Prochainement", p.soon.map(wide).join("")) : ""}
        <div id="perWith"></div>
        ${p.works.length ? `<section class="per-sec"><h2>Filmographie</h2>
          <div class="chips per-chips" id="perKind"${(nOf("movie") && nOf("series")) || nDir ? "" : " hidden"}>${[["all", "Tout", p.works.length], ...(nOf("movie") && nOf("series") ? [["movie", "Films", nOf("movie")], ["series", "Séries", nOf("series")]] : []), ...(nDir ? [["dir", "Réalisation", nDir]] : [])].map(([k, l, n]) => `<button class="chip" data-k="${k}">${l} <small>${n}</small></button>`).join("")}</div>
          <div class="lseg per-sort" id="perSort"${p.works.length > 3 ? "" : " hidden"} role="group" aria-label="Trier">${[["new", "Récents"], ["old", "Anciens"], ["pop", "Populaires"]].map(([k, l]) => `<button data-s="${k}">${l}</button>`).join("")}</div>
          <div class="per-grid" id="perGrid"></div></section>` : !p.soon.length ? `<div class="empty">${S.profile && S.profile.kids ? "Aucun titre pour enfants avec cette personne." : "Aucun film ni série trouvé."}</div>` : ""}
      </div></div>`;
    // Filtre et tri gardés au retour d'une fiche
    const st = screenPerson.st && screenPerson.st.id === p.id ? screenPerson.st : (screenPerson.st = { id: p.id, k: "all", s: "new" });
    const drawF = () => {
      const g = $("#perGrid"); if (!g) return;
      let l = p.works.filter((w) => st.k === "all" || w.type === st.k || (st.k === "dir" && p.directed.has(w.id))); // déjà dans l'ordre de popularité
      if (st.s === "new") l = [...l].sort((a, b) => yr(b) - yr(a));
      if (st.s === "old") l = [...l.filter(yr).sort((a, b) => yr(a) - yr(b)), ...l.filter((w) => !yr(w))];
      g.innerHTML = l.map(tall).join("");
      app.querySelectorAll("#perKind [data-k]").forEach((c) => c.classList.toggle("on", c.dataset.k === st.k));
      app.querySelectorAll("#perSort [data-s]").forEach((c) => { c.classList.toggle("on", c.dataset.s === st.s); c.setAttribute("aria-pressed", c.dataset.s === st.s); });
    };
    const on = (sel, fn) => { const el = $(sel); if (el) el.addEventListener("click", fn); };
    on("#perKind", (e) => { const b = e.target.closest("[data-k]"); if (b) { st.k = b.dataset.k; drawF(); } });
    on("#perSort", (e) => { const b = e.target.closest("[data-s]"); if (b) { st.s = b.dataset.s; drawF(); } });
    on("#perBack", () => history.back());
    on("#perRand", () => { const m = pool[Math.floor(Math.random() * pool.length)]; go(`#/title/${enc(m.type)}/${enc(m.id)}`); });
    drawF();
    const bio = $("#perBio"), bm = $("#perMore");
    if (bio) {
      requestAnimationFrame(() => { if (bio.scrollHeight <= bio.clientHeight + 2) bm.remove(); }); // biographie courte : pas de bouton
      bm.addEventListener("click", () => { const closed = bio.classList.toggle("clamp"); bm.textContent = closed ? "Lire la suite" : "Réduire"; bm.setAttribute("aria-expanded", String(!closed)); });
    }
    personPartners(p).then((l) => { const box = $("#perWith"); if (!box || curHash() !== at || !l.length) return;
      box.innerHTML = sec("Partenaires à l'écran", l.map((x) => `<a class="per-p" href="#/person/${enc(String(x.id))}">${faceHTML(timg(x.photo, "w185"))}<b>${esc(x.name)}</b><small>${x.n > 1 ? `${x.n} titres en commun` : esc(x.t)}</small></a>`).join("")); }).catch(() => {});
  }

  const PROVIDERS = [["8", "Netflix", "#e50914"], ["119", "Prime Video", "#0077a3"], ["337", "Disney+", "#113ccf"], ["381", "Canal+", "#111111"],
    ["350", "Apple TV+", "#555555"], ["531", "Paramount+", "#0064ff"], ["1899", "Max", "#002be7"]];
  /** Logos officiels intégrés (images TMDB, affichés même sans clé), complétés par TMDB quand c'est possible. */
  const PROV_DEF = {"8": "/rK1KljqmbvO9HQa1PBFLILWah72.png", "119": "/gMZdpavHmxFNnLpMHwVxfqeux2g.png", "337": "/5eZ872CghnHFLB1j8grszbrx0dx.png", "381": "/gliWKhLJVdm7QwL1braBCRko5dx.png", "350": "/v9SnyvYt0U3KGgBH3Sbh3z4yODe.png", "531": "/pkx3klJlwW5JdtaulvDx6hDNtch.png", "1899": "/skypuy7SXuugIQeYg0IglmzoKaS.png"};
  /** Logos officiels des plateformes (fournis par TMDB), mis en cache 7 jours. */
  let PROV_LOGOS = LS.get("provlogos", null);
  async function provLogos() {
    if (PROV_LOGOS && PROV_LOGOS.n && Date.now() - PROV_LOGOS.t < 7 * 864e5) return PROV_LOGOS.m;
    if (!tmdbOn()) return {};
    try {
      const m = {}, n = {};
      for (const k of ["movie", "tv"]) (await tget(`/watch/providers/${k}`, { watch_region: "FR" })).results.forEach((r) => { m[r.provider_id] = timg(r.logo_path, "w154"); n[r.provider_id] = r.provider_name; });
      PROV_LOGOS = { t: Date.now(), m, n }; LS.set("provlogos", PROV_LOGOS); return m;
    } catch { return {}; }
  }
  /** Nom officiel d'une plateforme : liste codée en dur, sinon nom donné par TMDB (en cache). */
  const provName = (id) => { const p = PROVIDERS.find((x) => x[0] === String(id)); return p ? p[1] : (PROV_LOGOS && PROV_LOGOS.n && PROV_LOGOS.n[id]) || "Plateforme"; };
  /** Plateformes utiles en France (par nom normalisé) : on écarte les doublons « Amazon Channel », « with ads », les boutiques d'achat et les offres étrangères. */
  const PROV_USEFUL = new Set(["netflix", "amazonprimevideo", "primevideo", "disney+", "disneyplus", "canal+", "appletv+", "appletvplus", "paramount+", "paramountplus", "max", "hbomax",
    "crunchyroll", "animationdigitalnetwork", "arte", "francetv", "tf1+", "tf1plus", "m6+", "m6plus", "6play", "ocs", "mubi", "plutotv", "rakutentv", "filmo", "shadowz", "shudder", "universcine", "youtube", "tubi", "tubitv", "plex"]);
  const provUseful = (id) => PROVIDERS.some((p) => p[0] === String(id)) || PROV_USEFUL.has(provName(id).toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[^a-z0-9+]/g, ""));
  /** Plateformes ajoutées sur l'accueil en plus des principales (seules celles que TMDB propose en France s'affichent). */
  const PROV_EXTRA = ["283", "513", "56", "234", "415", "1754", "1968", "2", "10", "1870", "35", "11", "300", "190", "475", "464", "430", "344", "99", "143", "510", "7", "3", "192", "188", "235"];
  function addExtraProvTiles(box) {
    if (!box) return;
    provLogos().then((m) => {
      if (!box.isConnected) return;
      const ids = PROV_EXTRA.filter((id) => m[id] && !box.querySelector(`a[href$="/${id}"]`) && provName(id) !== "Plateforme" && provUseful(id));
      ids.forEach((id) => {
        box.insertAdjacentHTML("beforeend", provTile(id, provName(id), "#2f5bff"));
        const tile = box.querySelector(`a[href$="/${id}"]`);
        const paint = (items) => {
          if (!tile || !items || !items.length) return;
          const item = items[Math.floor(Math.random() * items.length)];
          let bg = tile.querySelector(".pbg");
          if (!bg) { bg = document.createElement("img"); bg.className = "pbg"; bg.alt = ""; bg.loading = "lazy"; tile.prepend(bg); }
          bg.src = "https://image.tmdb.org/t/p/w500" + item.b;
        };
        paint((PROV_POOL[id] && PROV_POOL[id].l) || []);
        provPool(id).then(paint).catch(() => {});
      });
    });
  }
  /** Image de fond de chaque plateforme (une série populaire chez elle), visible même sans clé. */
  const PROV_BG = {"8": "/9P4IIMYY3HifqeruZq0ZZ9g7YUi.jpg", "337": "/9zcbqSxdsRMZWHYtyCd1nXPr2xq.jpg", "119": "/bq28ajZaoMyzEIm6REelqyqtEDZ.jpg", "381": "/3ZIWMs9vRjuss8RJWn2ijGRuwtE.jpg", "350": "/ixgFmf1X59PUZam2qbAfskx2gQr.jpg", "531": "/zW0v2YT74C6tRafzqqBkfSqLAN0.jpg", "1899": "/577eXC8wFQT0eUrJcgznSiFPRmk.jpg"};
  let PROV_IMG = LS.get("provimg", { t: 0, m: {} });
  let PROV_POOL = LS.get("provpool", {});
  function provTile(id, n, c) {
    const logo = (PROV_LOGOS && PROV_LOGOS.m[id]) || (PROV_DEF[id] ? "https://image.tmdb.org/t/p/w154" + PROV_DEF[id] : null);
    const pl = (PROV_POOL[id] && PROV_POOL[id].l) || [];
    const rb = pl.length ? pl[Math.floor(Math.random() * pl.length)].b : PROV_BG[id];
    const bg = (rb ? "https://image.tmdb.org/t/p/w500" + rb : null);
    return `<a class="prov ptile rich" style="--c:${c}" href="#/provider/${id}" aria-label="${esc(n)}">${bg ? `<img class="pbg" src="${esc(bg)}" alt="" loading="lazy" decoding="async">` : ""}<span class="pshade"></span>
      <span class="plogo">${logo ? `<img src="${esc(logo)}" alt="" onerror="this.remove()">` : esc(n.slice(0, 1))}</span><span class="ptx"><b>${esc(n)}</b><small>Films et séries</small></span></a>`;
  }
  /** Met à jour l'image de fond avec la série la plus populaire du moment (une fois par semaine). */
  async function fillProvImages() {
    if (!tmdbOn() || Date.now() - PROV_IMG.t < 7 * 864e5) return;
    const m = {};
    for (const [id] of PROVIDERS) {
      try { const d = await tget("/discover/tv", { watch_region: "FR", with_watch_providers: id, with_watch_monetization_types: "flatrate", sort_by: "popularity.desc" });
        const r = (d.results || []).find((x) => x.backdrop_path); if (r) m[id] = timg(r.backdrop_path, "w500"); } catch { /* */ }
    }
    if (Object.keys(m).length) { PROV_IMG = { t: Date.now(), m }; LS.set("provimg", PROV_IMG); }
  }
  /** Sélection « À la une » par plateforme : films et séries populaires du moment, renouvelée toutes les 12 h. */
  async function provPool(pid) {
    const c = PROV_POOL[pid];
    if (c && Date.now() - c.t < 12 * 36e5 && c.l.length) return c.l;
    const l = [];
    for (const [k, type] of [["movie", "movie"], ["tv", "series"]]) {
      try { const d = await tget(`/discover/${k}`, { watch_region: "FR", with_watch_providers: pid, with_watch_monetization_types: "flatrate", sort_by: "popularity.desc" });
        (d.results || []).filter((x) => x.backdrop_path).slice(0, 10).forEach((x) => l.push({ id: `tmdb:${type}:${x.id}`, type, n: x.title || x.name || "", b: x.backdrop_path })); } catch { /* */ }
    }
    if (l.length) { PROV_POOL[pid] = { t: Date.now(), l }; LS.set("provpool", PROV_POOL); }
    return l.length ? l : (c ? c.l : []);
  }
  function provPick(pid, l) {
    if (!l.length) return null;
    let last = ""; try { last = sessionStorage.getItem("tvo.provlast." + pid) || ""; } catch { /* */ }
    const pool = l.length > 1 ? l.filter((x) => x.id !== last) : l;
    const x = pool[Math.floor(Math.random() * pool.length)];
    try { sessionStorage.setItem("tvo.provlast." + pid, x.id); } catch { /* */ }
    return x;
  }
  function refreshProvTiles() {
    if (PROV_LOGOS && Object.keys(PROV_LOGOS.m).length) return;
    provLogos().then(() => document.querySelectorAll(".prov.ptile").forEach((a) => { const id = a.getAttribute("href").split("/").pop(); const p = PROVIDERS.find((x) => x[0] === id); if (p) a.outerHTML = provTile(...p); }));
  }

  const PROV_GENRES = [["28|10759", "Action et aventure"], ["35", "Comédies"], ["18", "Drames"], ["53|80", "Thrillers et policiers"], ["878|10765", "Science-fiction et fantastique"],
    ["16", "Animation"], ["10751|10762", "En famille"], ["27", "Horreur"], ["10749", "Romance"], ["99", "Documentaires"]];
  /** Rangée d'une page plateforme (utilisée par la page et par « Voir tout »). */
  const provRow = (pid, type, sort, name, g) => ({ key: `prov|${pid}|${type}|${sort}|${g || ""}`, title: name, a: TMDB.addon,
    c: { type, id: `pv_${pid}_${sort}_${g || ""}`, name, extra: [{ name: "skip", isRequired: false, options: [] }], extraRequired: [], extraSupported: [] }, extra: {} });
  /** Retrouve une rangée de plateforme à partir de sa clé « prov|id|type|tri|genre » (pour « Voir tout »). */
  function provRowFromKey(key) {
    const [, pid, type, sort, g] = String(key).split("|");
    if (!pid || !type || !sort) return null;
    const mv = type === "movie";
    let name = sort === "pop" && !g ? (mv ? "Films populaires" : "Séries populaires") : sort === "new" ? (mv ? "Nouveaux films" : "Nouvelles séries") : sort === "top" ? (mv ? "Films les mieux notés" : "Séries les mieux notées") : "";
    if (!name && g) { const f = PROV_GENRES.find(([ids]) => { const a = ids.split("|"); return (mv ? a[0] : a[1] || a[0]) === g; }); name = f ? f[1] : "Catalogue"; }
    return provRow(pid, type, sort, name || "Catalogue", g);
  }
  /** Toutes les plateformes (logos cliquables). Liste TMDB pour la France ; à défaut, les plateformes intégrées. */
  async function screenPlatforms() {
    setTabs("home");
    app.innerHTML = header("Plateformes", `<button class="icon-btn" onclick="history.back()" aria-label="Retour">${ICON.back}</button>`)
      + `<div class="pad small muted" id="plStatus" style="margin:10px 0 14px">Chargement…</div><div class="plgrid" id="plGrid"></div>`;
    const logos = tmdbOn() ? await provLogos() : {};
    const ids = [...new Set([...PROVIDERS.map((p) => p[0]), ...Object.keys(logos)])];
    const names = Object.fromEntries(PROVIDERS.map((p) => [p[0], p[1]]));
    const cols = Object.fromEntries(PROVIDERS.map((p) => [p[0], p[2]]));
    const name = (id) => names[id] || provName(id);
    const logoOf = (id) => logos[id] || (PROV_DEF[id] ? "https://image.tmdb.org/t/p/w154" + PROV_DEF[id] : "");
    // Plateformes triées par nom (ordre alphabétique)
    const ordered = [...PROVIDERS.map((p) => p[0]), ...ids.filter((id) => !names[id] && provUseful(id))].sort((x, y) => name(x).localeCompare(name(y), "fr"));
    $("#plGrid").innerHTML = ordered.map((id) => {
      const lg = logoOf(id);
      return `<a class="plcard" data-provider="${id}" href="#/provider/${id}" aria-label="${esc(name(id))}" title="${esc(name(id))}" style="--c:${cols[id] || "#20242c"}">
        <span class="plbackdrop" aria-hidden="true"></span><span class="plveil"></span>
        <span class="pllogo">${lg ? `<img src="${esc(lg)}" alt="" loading="lazy" decoding="async" onerror="this.remove()">` : `<b>${esc(name(id).slice(0, 1))}</b>`}</span>
        <span class="plcaption">${esc(name(id))}</span>
      </a>`;
    }).join("");
    $("#plStatus").textContent = tmdbOn() ? `${ordered.length} plateformes disponibles en France` : "Ajoute ta clé TMDB pour voir toutes les plateformes";
    // Chaque tuile reçoit un vrai backdrop de film/série disponible sur la plateforme (France).
    if (tmdbOn()) ordered.forEach((id) => {
      const card = document.querySelector(`.plcard[data-provider="${id}"]`);
      const apply = (items) => {
        if (!card || !items || !items.length) return;
        const chosen = items[Math.floor(Math.random() * items.length)];
        const layer = card.querySelector(".plbackdrop");
        if (layer && chosen.b) layer.style.backgroundImage = `url("https://image.tmdb.org/t/p/w500${chosen.b}")`;
      };
      apply((PROV_POOL[id] && PROV_POOL[id].l) || []);
      provPool(id).then(apply).catch(() => {});
    });
  }
  // ---- Studios et chaînes ----
  const studioRow = (id, type, title) => ({ key: `studio|${id}|${type}|${title}`, title, a: TMDB.addon, c: tcat(type, id, title), extra: {} });
  /** Aperçu d'une page : images de ses titres connus et nombre de titres (requête gardée en mémoire). */
  const pageLook = async (key, type) => {
    const k = type === "series" ? "tv" : "movie", prm = pageParams(key + "_pop", k); if (!prm) return { n: 0, l: [] };
    const d = await tget(`/discover/${k}`, { ...prm, page: "1" });
    return { n: d.total_results || 0, l: (d.results || []).filter((x) => x.backdrop_path).slice(0, 6).map((x) => ({ id: `tmdb:${type}:${x.id}`, type, n: x.title || x.name || "", b: x.backdrop_path })) };
  };
  const nbT = (n, one, many) => (n > 0 ? `${n.toLocaleString("fr-FR")} ${n > 1 ? many : one}` : "");
  /** Carte « Productions » : image d'un titre du studio, logo sur sa plaque, nom et nombre de titres. */
  const makerCard = (c, type) => `<a class="mk" href="#/studio/${esc(c.key)}/${enc(c.name)}/${type}" data-mk="${esc(c.key)}" data-t="${c.key.startsWith("net_") ? "series" : type}">
      ${c.logo ? `<span class="plq"><img src="${esc(c.logo)}" alt="" loading="lazy" decoding="async"></span>` : ""}<span class="mkt"><b>${esc(c.name)}</b><small>${c.key.startsWith("net_") ? "Chaîne" : "Studio"}</small></span></a>`;
  function bindMakers(root) {
    const io = new IntersectionObserver((es) => es.forEach(async (e) => {
      if (!e.isIntersecting) return;
      const el = e.target; io.unobserve(el);
      try {
        const t = el.dataset.t, r = await pageLook(el.dataset.mk, t), x = r.l[(+el.dataset.mk.split("_")[1] || 0) % Math.max(1, r.l.length)];
        const nb = nbT(r.n, t === "series" ? "série" : "film", t === "series" ? "séries" : "films"); if (nb) el.querySelector("small").textContent = nb;
        if (x) { const im = new Image(); im.alt = ""; im.className = "mkbg"; im.onload = () => { el.prepend(im); requestAnimationFrame(() => im.classList.add("on")); }; im.src = "https://image.tmdb.org/t/p/w500" + x.b; }
      } catch { /* la carte reste avec son logo et son nom */ }
    }), { rootMargin: "200px" });
    root.querySelectorAll("[data-mk]").forEach((el) => io.observe(el));
  }
  /** Grands studios à parcourir : numéro TMDB, nom affiché, mot attendu dans le nom officiel (mêmes studios que sur la télé). */
  const STUDIOS = [["2", "Disney", "disney"], ["3", "Pixar", "pixar"], ["420", "Marvel Studios", "marvel"], ["1", "Lucasfilm", "lucasfilm"], ["174", "Warner Bros.", "warner"], ["33", "Universal", "universal"], ["4", "Paramount", "paramount"], ["5", "Columbia", "columbia"], ["25", "20th Century Fox", "20th century"], ["127928", "20th Century Studios", "20th century"], ["521", "DreamWorks Animation", "dreamworks"], ["6704", "Illumination", "illumination"], ["10342", "Studio Ghibli", "ghibli"], ["41077", "A24", "a24"], ["12", "New Line Cinema", "new line"], ["923", "Legendary", "legendary"], ["3172", "Blumhouse", "blumhouse"], ["1632", "Lionsgate", "lionsgate"], ["9", "Gaumont", "gaumont"], ["694", "StudioCanal", "studiocanal"], ["2251", "Sony Pictures Animation", "sony"], ["21", "Metro-Goldwyn-Mayer", "metro"]];
  let studiosP = null;
  /** Studios avec leur logo officiel, gardés 7 jours. Un numéro qui ne correspond pas au nom attendu est écarté. */
  const studios = () => {
    const old = LS.get("studios1", null); if (old && old.l.length && Date.now() - old.t < 7 * 864e5) return Promise.resolve(old.l);
    return studiosP = studiosP || Promise.all(STUDIOS.map(async ([id, name, word]) => {
      const d = await tget(`/company/${id}`).catch(() => null);
      return d && d.logo_path && String(d.name || "").toLowerCase().includes(word) ? { key: "comp_" + id, name, logo: timg(d.logo_path, "w300") } : null;
    })).then((l) => { l = l.filter(Boolean); if (l.length) LS.set("studios1", { t: Date.now(), l }); studiosP = null; return l; });
  };
  /** Rangée « Studios » : même place et même logique que sur la télé. Absente tant que rien n'est chargé. */
  function studioSection(type, plain) {
    const sec = document.createElement("section"); sec.className = "section"; sec.hidden = true;
    studios().then((l) => { if (!l.length) return; sec.hidden = false;
      sec.innerHTML = `<h2 class="section-title"><span class="st${plain ? " plain" : ""}">${plain ? "" : ICON.clap}Studios</span><a href="#/studios/${type}">Voir tout ›</a></h2><div class="nv-row nv-makers">${l.slice(0, 12).map((c) => makerCard(c, type)).join("")}</div>`;
      bindMakers(sec); }).catch(() => {});
    return sec;
  }
  async function screenStudios(type) {
    setTabs("home"); type = type === "series" ? "series" : "movie";
    app.innerHTML = header("Studios", backBtn()) + `<h1 class="page-title st-title">Studios</h1><div class="pad small muted" id="mkS" style="margin:10px 0 14px">Chargement…</div><div class="mkgrid pad" id="mkG"></div>`;
    const g = $("#mkG"), l = tmdbOn() ? await studios().catch(() => []) : []; if (!document.body.contains(g)) return;
    $("#mkS").textContent = l.length ? `${l.length} studios` : "Les studios ne sont pas joignables pour le moment.";
    g.innerHTML = l.map((c) => makerCard(c, type)).join(""); bindMakers(g);
  }
  const backBtn = () => `<button class="icon-btn" onclick="history.back()" aria-label="Retour">${ICON.back}</button>`;
  /** En-tête commun (studio, chaîne, plateforme, catégorie, saga) : image, nature de la page, nom, chiffres, logo. */
  const pageHero = ({ eyebrow, name, meta, logo = "", bg = "", color = "var(--accent, #2f5bff)" }) => `<div class="pv-hero pv2 st-hero" id="sth" style="--c:${color}">${bg ? `<img class="pv-bg" src="${esc(bg)}" alt="">` : ""}<div class="shade"></div>
        <div class="pv-brand"><span id="stl"${logo ? "" : " hidden"}>${logo}</span><div class="st-tx"><small>${esc(eyebrow)}</small><h1 id="sth1">${esc(name)}</h1><p id="stm">${esc(meta)}</p></div></div><a class="pv-une" hidden></a></div>`;
  /** Page commune : Films / Séries, puis les mêmes rangées partout (populaires, nouveautés, mieux notés, genres). */
  function screenUniverse({ key, eyebrow, name, place, type, logo, bg, color, more }) {
    const [kd, sid] = key.split("_"), net = kd === "net", kids = !!(S.profile && S.profile.kids);
    let t = net || type === "series" ? "series" : "movie";
    app.innerHTML = header("", backBtn()) + pageHero({ eyebrow, name, meta: place || (net ? "Séries" : "Films et séries"), logo, bg, color })
      + (net ? "" : `<div class="seg pv-seg" id="stk" role="tablist"><button data-k="movie" role="tab">Films</button><button data-k="series" role="tab">Séries</button></div>`) + `<div id="rows"></div>`;
    const hero = $("#sth"), here = () => document.body.contains(hero);
    if (!tmdbOn()) { $("#rows").innerHTML = `<div class="empty"><h2>Catalogue indisponible</h2>Le service de titres (TMDB) n'est pas joignable pour le moment.</div>`; return; }
    const mk = (sort, title, g) => (kd === "prov" ? provRow(sid, t, sort, title, g) : studioRow(`${key}_${sort}${g ? "_" + g : ""}`, t, title));
    const draw = () => {
      document.querySelectorAll("#stk button").forEach((b) => { b.classList.toggle("on", b.dataset.k === t); b.setAttribute("aria-selected", b.dataset.k === t); });
      const f = t === "movie", own = kd === "gen" ? String((f ? TMDB.MOVIE : TMDB.TV)[sid]) : "";
      $("#rows").innerHTML = "";
      lazyRows($("#rows"), [mk("pop", f ? "Films populaires" : "Séries populaires"), mk("new", f ? "Nouveaux films" : "Nouvelles séries"), mk("top", f ? "Films les mieux notés" : "Séries les mieux notées"),
        ...PROV_GENRES.map(([g, n]) => { const a = g.split("|"); return [f ? a[0] : a[1] || a[0], n]; }).filter(([g]) => !(f && /^107/.test(g)) && g !== own && !kids).map(([g, n]) => mk("pop", n, g))], null, { min: 4 });
    };
    const seg = $("#stk"); if (seg) seg.addEventListener("click", (e) => { const b = e.target.closest("[data-k]"); if (b && b.dataset.k !== t) { t = b.dataset.k; draw(); } });
    draw();
    const none = { n: 0, l: [] };
    Promise.all([more ? more().catch(() => ({})) : {}, net ? none : pageLook(key, "movie").catch(() => none), pageLook(key, "series").catch(() => none)]).then(([d, mv, tv]) => {
      if (!here()) return;
      if (d.logo) { const l = $("#stl"); l.innerHTML = d.logo; l.hidden = false; }
      if (d.name) $("#sth1").textContent = d.name;
      const line = [d.place || place, nbT(mv.n, "film", "films"), nbT(tv.n, "série", "séries")].filter(Boolean).join(" · "); if (line) $("#stm").textContent = line;
      // Rien d'un côté (studio sans séries, catégorie sans films…) : pas de bouton vide
      if (seg && (!mv.n !== !tv.n)) { seg.hidden = true; const only = mv.n ? "movie" : "series"; if (t !== only) { t = only; draw(); } }
      const pool = (t === "series" ? tv.l : mv.l).length ? (t === "series" ? tv.l : mv.l) : [...mv.l, ...tv.l], x = provPick("pg" + key, pool); if (!x) return;
      const im = new Image(); im.className = "pv-bg"; im.alt = ""; im.style.opacity = "0";
      im.onload = () => { if (!here()) return; const old = hero.querySelector(".pv-bg"); if (old) old.after(im); else hero.prepend(im); requestAnimationFrame(() => { im.style.transition = "opacity .5s ease"; im.style.opacity = ""; }); if (old) setTimeout(() => old.remove(), 600); };
      im.src = "https://image.tmdb.org/t/p/w1280" + x.b;
      const a = hero.querySelector(".pv-une"); a.href = `#/title/${enc(x.type)}/${enc(x.id)}`; a.textContent = `À la une · ${x.n} ›`; a.hidden = false;
    });
  }
  /** Page d'un studio ou d'une chaîne, ouverte depuis « Productions » sur une fiche. */
  function screenStudio(key, name, type) {
    setTabs("home");
    if (!/^(comp|net)_\d+$/.test(key || "")) return go("#/home");
    const net = key.startsWith("net_");
    screenUniverse({ key, eyebrow: net ? "Chaîne" : "Studio", name, type, more: async () => {
      const d = await tget(`/${net ? "network" : "company"}/${key.split("_")[1]}`); let place = "";
      try { place = d.origin_country ? new Intl.DisplayNames(["fr"], { type: "region" }).of(d.origin_country) : ""; } catch { /* */ }
      return { place, logo: d.logo_path ? `<span class="plq"><img src="${esc(timg(d.logo_path, "w300"))}" alt=""></span>` : "" };
    } });
  }
  async function screenProvider(pid) {
    setTabs("home");
    const pr = PROVIDERS.find((x) => x[0] === pid) || [pid, provName(pid), "#2f5bff"], lg = (u) => (u ? `<img class="pv-logo" src="${esc(u)}" alt="">` : "");
    screenUniverse({ key: "prov_" + pid, eyebrow: "Plateforme", name: pr[1], place: "En France", color: pr[2], bg: PROV_BG[pid] ? "https://image.tmdb.org/t/p/w1280" + PROV_BG[pid] : "",
      logo: lg((PROV_LOGOS && PROV_LOGOS.m[pid]) || (PROV_DEF[pid] ? "https://image.tmdb.org/t/p/w300" + PROV_DEF[pid] : "")),
      more: async () => { const m = await provLogos(); return { logo: lg(m[pid]), name: provName(pid) }; } });
  }

  // Catégories en rectangles avec image (une affiche de film par genre, mise en cache 7 jours)
  const GENRE_TILES = [["Action", "#ef4444"], ["Adventure", "#f97316"], ["Comedy", "#f59e0b"], ["Drama", "#a855f7"], ["Thriller", "#14b8a6"], ["Horror", "#991b1b"],
    ["Sci-Fi", "#6366f1"], ["Fantasy", "#8b5cf6"], ["Animation", "#22c55e"], ["Family", "#06b6d4"], ["Crime", "#64748b"], ["Mystery", "#475569"],
    ["Romance", "#ec4899"], ["War", "#57534e"], ["History", "#b45309"], ["Western", "#c2410c"], ["Documentary", "#0ea5e9"]];
  /** Profil enfant : seules ces catégories sont proposées (même liste que sur la télé). */
  const KIDS_GENRES = ["Animation", "Comedy", "Family", "Adventure", "Fantasy"];
  let GENRE_IMG = LS.get("genreimg", { t: 0, m: {} });
  /** Images par défaut des catégories (visibles même sans clé TMDB). */
  const GENRE_DEF = {"Action": "/cKvDv2LpwVEqbdXWoQl4XgGN6le.jpg", "Adventure": "/c7btGYblBnfAaw713WvFM0Kimc7.jpg", "Comedy": "/sMmG82PtjK8A9rVc34gwKQtCm3A.jpg", "Drama": "/bybAHw5fenKXRFI4phanPhpljlT.jpg", "Thriller": "/yE766yhgg98tKwTKd8CyNvAtmn6.jpg", "Crime": "/axRYPjeLD4zjJNaIw4TPopbKVfs.jpg", "Sci-Fi": "/subj7knTn4DeS6KS7qI66EQKe9i.jpg", "Fantasy": "/hofnlIyF6bePkgQOpcuRWLvzf15.jpg", "Horror": "/3icyRAqgakNcQn6aDVz9libFmBA.jpg", "Romance": "/sCzcYW9h55WcesOqA12cgEr9Exw.jpg", "Animation": "/qjTqY5coNiz6sVtPng40IzltsoN.jpg", "Family": "/rueyXwlewVPAP5NkqCUJx4RjhqB.jpg", "Mystery": "/qqHFLg90IUSoTmSMpKOOW5RyqN3.jpg", "History": "/neeNHeXjMF5fXoCJRsOmkNGC7q.jpg", "War": "/zb6fM1CX41D9rF9hdgclu0peUmy.jpg", "Western": "/2oZklIzUbvZXXzIFzv7Hi68d6xf.jpg", "Documentary": "/dUbP1HNdI0aCq1zgRJw28PWSqmk.jpg"};
  function genreTilesHTML(type = "movie") {
    const kids = !!(S.profile && S.profile.kids);
    return `<div class="gtiles">${GENRE_TILES.filter(([g]) => (type !== "series" || g in TMDB.TV) && (!kids || KIDS_GENRES.includes(g))).map(([g, c]) => {
      const img = GENRE_IMG.m[g] || (GENRE_DEF[g] ? "https://image.tmdb.org/t/p/w500" + GENRE_DEF[g] : null);
      return `<a class="gtile" style="--c:${c}" href="#/genre/${type}/${enc(g)}" data-gt="${g}">${img ? `<img src="${esc(img)}" alt="" loading="lazy" decoding="async">` : ""}<span class="gshade"></span><b>${esc(genreLabel(g))}</b></a>`;
    }).join("")}</div>`;
  }
  async function fillGenreImages(root) {
    if (!tmdbOn()) return;
    if (Date.now() - GENRE_IMG.t > 7 * 864e5) GENRE_IMG = { t: Date.now(), m: {} };
    const used = new Set(Object.values(GENRE_IMG.m));
    for (const [g] of GENRE_TILES) {
      if (GENRE_IMG.m[g]) continue;
      try {
        const d = await tget("/discover/movie", { with_genres: TMDB.MOVIE[g], sort_by: "popularity.desc", "vote_count.gte": "300" });
        const r = (d.results || []).find((x) => x.backdrop_path && !used.has(timg(x.backdrop_path, "w500")));
        if (!r) continue;
        const u = timg(r.backdrop_path, "w500"); used.add(u); GENRE_IMG.m[g] = u;
        if (root) root.querySelectorAll(`[data-gt="${g}"]`).forEach((t) => { if (!t.querySelector("img")) t.insertAdjacentHTML("afterbegin", `<img src="${esc(u)}" alt="">`); });
      } catch { break; }
    }
    LS.set("genreimg", GENRE_IMG);
  }

  /** Carrousel « Tendances pour toi » : grande affiche au centre. */
  let carTimer = null;
  let discoverHeroTimer = null;
  const HERO_CACHE = {}; // dernier en-tête affiché (accueil, Kids) : réaffiché tout de suite en revenant
  const CAR_POS = {}; // affiche centrale du carrousel, par page (retrouvée en revenant)
  /** [top] : la liste est le Top 10 de la semaine, dans l'ordre (on affiche le rang). */
  function renderCarousel(el, list, top) {
    // Titres sans affiche ou dont le nom n'est pas traduit (écriture chinoise, japonaise, coréenne…) : pas dans l'en-tête
    const foreign = /[\u3040-\u30ff\u3400-\u9fff\uac00-\ud7af\u0600-\u06ff\u0400-\u04ff]/;
    const items = (list.filter((m) => m.poster && !foreign.test(m.name || "")).length >= 3 ? list.filter((m) => m.poster && !foreign.test(m.name || "")) : list.filter((m) => m.poster)).slice(0, HERO_MAX);
    clearInterval(carTimer);
    el.innerHTML = `<div class="car-wrap"><div class="car-bg" id="carBg"></div>
      <div class="carousel" id="car">${items.map((m, i) => `<button class="cslide" data-i="${i}" data-open="${esc(m.type)}|${esc(m.id)}" aria-label="${esc(m.name)}">
        <img src="${esc(hiPoster(m.poster))}" srcset="${esc(hiSrcset(m.poster))}" sizes="100vw" alt="" decoding="async" ${i > 5 ? 'loading="lazy"' : (i > 2 ? 'loading="eager"' : 'fetchpriority="high"')}><span class="shine"></span></button>`).join("")}</div>
      <div class="car-info" id="carInfo"></div>
      <div class="car-dots" id="carDots">${items.map((_, i) => `<i data-d="${i}"></i>`).join("")}</div></div>`;
    const car = $("#car"), bg = $("#carBg"), info = $("#carInfo"), dots = $("#carDots");
    const slides = [...car.children];
    const LAYERED = () => window.innerWidth < 1024; el.querySelector(".car-wrap").classList.toggle("fullhero", LAYERED());
    // Cartes superposées : image paysage (fond du film) plutôt que l'affiche verticale
    if (LAYERED()) slides.forEach((sl, i) => { const m = items[i], im = sl.querySelector("img"); const bgU = m && m.background && String(m.background).replace(/(image\.tmdb\.org\/t\/p\/)(original|w\d+)\//, "$1w1280/");
      if (im && bgU) { im.removeAttribute("srcset"); im.src = bgU; im.onerror = () => { im.onerror = null; im.src = hiPoster(m.poster); }; } });
    let cur = -1, user = 0, first = true; const born = Date.now();
    const posKey = curHash() || "#/home";
    const show = (i) => {
      if (i === cur || !items[i]) return; cur = i; const m = items[i]; CAR_POS[posKey] = i;
      // Pendant la mise en place de la page (0,8 s), aucun fondu : sinon le fond « tremble » à l'ouverture
      const instant = first || Date.now() - born < 800; first = false;
      // Fond cinématique : fondu enchaîné + lent zoom (Ken Burns) sur l'image du film
      const img = new Image(); img.alt = ""; img.className = "kb kb" + (i % 3); img.decoding = "async";
      img.src = m.background || m.poster;
      const old = [...bg.querySelectorAll("img")];
      // Première image (arrivée sur la page) : affichée tout de suite, sans fondu, pour éviter le clignotement
      const reveal = () => { bg.appendChild(img);
        if (instant) { img.style.transition = "none"; img.classList.add("in"); old.forEach((o) => o.remove()); setTimeout(() => { img.style.transition = ""; }, 60); return; }
        requestAnimationFrame(() => img.classList.add("in")); old.forEach((o) => { o.classList.remove("in"); setTimeout(() => o.remove(), 1400); }); };
      if (instant) reveal(); else if (img.complete) reveal(); else { img.onload = reveal; img.onerror = reveal; }
      info.classList.remove("swap"); if (!instant) { void info.offsetWidth; info.classList.add("swap"); }
      info.innerHTML = `${top ? `<span class="car-rank">N° ${list.indexOf(m) + 1} cette semaine</span>` : ""}<b class="car-t${longCls(m.name)}">${esc(m.name)}</b><span class="car-meta">${[m.releaseInfo, typeLabel(m.type, false), (m.genres || []).slice(0, 2).map(genreLabel).join(", ")].filter(Boolean).map((x) => `<i>${esc(x)}</i>`).join("")}${m.imdbRating ? `<em class="car-rate">★ ${esc(m.imdbRating)}</em>` : ""}</span>${m.description ? `<p class="car-syn">${esc(m.description)}</p>` : ""}
        <div class="car-act"><button class="btn primary sm" data-open="${esc(m.type)}|${esc(m.id)}">${ICON.play || "▶"} Regarder</button>
        <button class="btn sm car-list" id="carList" aria-label="Ma liste">${inLib(m.id) ? "✓" : "+"}<span> Ma liste</span></button></div>`;
      const cl = info.querySelector("#carList"); if (cl) cl.addEventListener("click", (e) => { e.stopPropagation(); toggleLib(m); e.currentTarget.innerHTML = (inLib(m.id) ? "✓" : "+") + "<span> Ma liste</span>"; });
      [...dots.children].forEach((d, k) => d.classList.toggle("on", k === i));
    };
    const layout = () => {
      const mid = car.scrollLeft + car.clientWidth / 2; let best = 0, bd = 1e9;
      slides.forEach((sl, i) => {
        const c = sl.offsetLeft + sl.offsetWidth / 2, d = (c - mid) / sl.offsetWidth;
        const ad = Math.min(Math.abs(d), 1.6);
        if (LAYERED()) {
          // Grand en-tête plein écran (téléphone) : l'image visible est le fond (fondu enchaîné) ; les diapositives restent invisibles, pour le balayage et le toucher
          sl.style.transform = ""; sl.style.opacity = ""; sl.style.zIndex = "";
        } else {
        sl.style.transform = `perspective(900px) translateZ(${-ad * 90}px) rotateY(${Math.max(-1, Math.min(1, d)) * -16}deg) scale(${1 - ad * 0.06})`;
        sl.style.opacity = String(1 - ad * 0.35);
        }
        sl.classList.toggle("center", ad < 0.3);
        if (Math.abs(d) < bd) { bd = Math.abs(d); best = i; }
      });
      show(best);
      // Plein écran : le texte s'efface pendant le balayage et revient quand la nouvelle image est en place
      if (LAYERED()) info.style.opacity = String(Math.max(0, 1 - bd * 2.5));
    };
    let raf = 0; car.addEventListener("scroll", () => { cancelAnimationFrame(raf); raf = requestAnimationFrame(layout); }, { passive: true });
    const goTo = (i, smooth = true) => { const sl = slides[(i + slides.length) % slides.length]; if (sl) car.scrollTo({ left: sl.offsetLeft - (car.clientWidth - sl.offsetWidth) / 2, behavior: smooth ? "smooth" : "instant" }); };
    dots.addEventListener("click", (e) => { const d = e.target.closest("[data-d]"); if (d) { user = Date.now(); goTo(+d.dataset.d); } });
    ["touchstart", "pointerdown", "wheel"].forEach((ev) => car.addEventListener(ev, () => (user = Date.now()), { passive: true }));
    // Placement immédiat (pas d'image intermédiaire) sur la même affiche qu'au dernier passage sur cette page
    const start = CAR_POS[posKey] != null && CAR_POS[posKey] < slides.length ? CAR_POS[posKey] : Math.min(1, slides.length - 1);
    // iPhone : le « magnétisme » du défilement (scroll-snap) recalait l'affiche juste après l'ouverture de la page,
    // ce qui la faisait trembler. Il est coupé pendant la mise en place et revient dès que l'on touche le carrousel.
    car.style.scrollSnapType = "none";
    const snapOn = () => { car.style.scrollSnapType = ""; };
    ["touchstart", "pointerdown", "wheel"].forEach((ev) => car.addEventListener(ev, snapOn, { passive: true, once: true }));
    goTo(start, false); layout();
    requestAnimationFrame(() => { if (cur !== start) { goTo(start, false); layout(); } });
    carTimer = setInterval(() => {
      if (!document.body.contains(car)) return clearInterval(carTimer);
      if (document.hidden || Date.now() - user < 8000) return;
      goTo(cur + 1 >= slides.length ? 0 : cur + 1);
    }, 7000);
  }


  /** Découvrir : recherche + Films / Séries + catégories + plateformes. */
  function screenDiscover(focusSearch) {
    clearInterval(discoverHeroTimer); discoverHeroTimer = null;
    setTabs("discover");
    const di = LS.get("discimg", { t: 0, m: {} });
    const dtile = (k, href, icon, label, sub, cls = "") => `<a class="dx ${cls}" href="${href}" data-dx="${k}">${di.m[k] ? `<img src="${esc(di.m[k])}" alt="" loading="lazy" decoding="async">` : ""}
      <span class="dx-shade"></span><span class="dx-txt">${icon}<b>${label}</b><small>${sub}</small></span></a>`;
    app.innerHTML = topBar("Découvrir") + `<div class="pad"><div class="search-box">${ICON.search}
      <input class="field" id="q" type="search" enterkeyhint="search" placeholder="Film, série, saga, acteur…" value="" autocomplete="off" autocorrect="off"></div></div>
      <div id="dxRes" hidden></div>
      <div id="dxBody"><div class="dx-grid pad">
        ${dtile("movie", "#/movies", ICON.clap, "Films", "Nouveautés, tendances, classiques")}
        ${dtile("series", "#/series", ICON.series, "Séries", "Les séries du moment")}
        ${dtile("kids", "#/kids", ICON.smile, "Kids", "Pour toute la famille")}
        ${dtile("saga", "#/collections", ICON.movie, "Sagas", "Collections complètes")}</div>
      <section class="section" id="top10" hidden><h2 class="section-title"><span class="st plain">Top 10 de la semaine</span></h2><div class="row top10" id="top10Row"></div></section>
      <div id="rows"></div></div>`;
    // Recherche intégrée : en tapant, les résultats remplacent les tuiles ; champ vide, on retrouve Découvrir
    {
      const q = $("#q"), res = $("#dxRes"), body = $("#dxBody");
      const show = (b) => { body.hidden = !b; res.hidden = b; };
      let keep = 0;
      res.addEventListener("pointerdown", () => { keep = Date.now(); });
      const run = bindSearch(q, res, {
        active: () => show(false),
        empty: () => { if (document.activeElement === q) { show(false); searchHome(res, (t) => { q.value = t; run(); }); } else show(true); },
      });
      q.addEventListener("focus", () => { if (q.value.trim().length < 2) run(); });
      q.addEventListener("blur", () => setTimeout(() => { if (q.value.trim().length < 2 && Date.now() - keep > 700) show(true); }, 350));
      if (focusSearch) setTimeout(() => q.focus(), 150);
    }
    // Images des tuiles et Top 10 : films tendance (rafraîchis une fois par jour)
    if (tmdbOn()) (async () => {
      try {
        const [mv, tv] = (await Promise.all([tget("/trending/movie/week"), tget("/trending/tv/week")])).map((d) => ({ ...d, results: (d.results || []).filter(featured) }));
        const taken = new Set(); // jamais deux fois la même image sur les tuiles
        const pick = (l, n) => { const x = (l.results || []).filter((o) => o.backdrop_path && !taken.has(o.backdrop_path)); if (!x.length) return null; const b = x[n % x.length].backdrop_path; taken.add(b); return timg(b, "w780"); };
        const day = new Date().getDate();
        if (Date.now() - di.t > 6 * 36e5 || !di.m.movie) {
          const movieB = pick(mv, day), seriesB = pick(tv, day); let kidsB = null, sagaB = null;
          try { kidsB = pick(await tget("/discover/movie", { with_genres: "16", sort_by: "popularity.desc", "vote_count.gte": "300" }), day); } catch { /* */ }
          try { sagaB = pick(await tget("/discover/movie", { with_genres: "12", sort_by: "popularity.desc", "vote_count.gte": "3000" }), day + 3); } catch { /* */ }
          const m = { movie: movieB, series: seriesB, kids: kidsB, saga: sagaB };
          LS.set("discimg", { t: Date.now(), m });
          Object.entries(m).forEach(([k, u]) => { const t = app.querySelector(`[data-dx="${k}"]`); if (t && u) { const old = t.querySelector("img"); if (old) old.src = u; else t.insertAdjacentHTML("afterbegin", `<img src="${esc(u)}" alt="">`); } });
        }
        // À l'affiche : un film tendance du jour, en grand
        const hp = (mv.results || []).filter((o) => o.backdrop_path && o.overview).slice(0, 8);
        const hel = $("#dHero");
        let heroIndex = hp.length ? day % hp.length : 0;
        const showDiscoverHero = () => {
          if (!hel || !document.body.contains(hel)) { clearInterval(discoverHeroTimer); discoverHeroTimer = null; return; }
          const h = hp[heroIndex]; if (!h) return;
          const m = tpreview(h, "movie");
          hel.classList.remove("skeleton"); hel.hidden = false;
          hel.innerHTML = `<img src="${esc(timg(h.backdrop_path, "w780"))}" alt=""><span class="dhero-shade"></span>
            <span class="dhero-txt"><small>À l'affiche cette semaine</small><b>${esc(m.name)}</b>
            <span class="dhero-meta">${[m.releaseInfo, m.imdbRating ? "★ " + m.imdbRating : ""].filter(Boolean).map(esc).join(" · ")}</span>
            <button class="dhero-btn" data-open="movie|${esc(m.id)}">${ICON.play || ""}<span>Voir la fiche</span></button></span>`;
          heroIndex = (heroIndex + 1) % hp.length;
        };
        if (hp.length && hel) {
          showDiscoverHero();
          if (hp.length > 1) discoverHeroTimer = setInterval(showDiscoverHero, 10000);
        }
        // Rangées : séries du moment, au cinéma bientôt
        const dr = $("#dRows");
        if (dr) {
          const prow = (t, list, type) => list.length ? `<section class="section"><h2 class="section-title"><span class="st plain">${t}</span></h2><div class="row">${list.map(posterHTML).join("")}</div></section>` : "";
          const tvl = (tv.results || []).map((o) => tpreview(o, "series")).filter((x) => x && x.poster).slice(0, 16);
          const mvl = (mv.results || []).map((o) => tpreview(o, "movie")).filter((x) => x && x.poster).slice(0, 16);
          dr.innerHTML = prow("Films du moment", mvl, "movie") + prow("Séries du moment", tvl, "series");
          try {
            const up = await tget("/movie/upcoming", { region: "FR" });
            const ul = (up.results || []).map((o) => tpreview(o, "movie")).filter((x) => x && x.background).slice(0, 12);
            if (ul.length) dr.insertAdjacentHTML("beforeend", `<section class="section"><h2 class="section-title"><span class="st plain">Bientôt au cinéma</span></h2><div class="row">${ul.map(landHTML).join("")}</div></section>`);
          } catch { /* */ }
        }
        const mix = S.profile && S.profile.kids ? [] : await top10Items(null);
        const row = $("#top10Row"); if (!row || mix.length < 3) return;
        row.innerHTML = t10HTML(mix);
        $("#top10").hidden = false;
      } catch { /* hors ligne */ }
    })();
    const rowsEl = $("#rows");
    rowsEl.innerHTML = `<section class="section"><h2 class="section-title"><span class="st plain">Catégories</span>
        <span class="seg" id="catSeg"><button class="on" data-t="movie">Films</button><button data-t="series">Séries</button></span></h2>
        <div id="catTiles">${genreTilesHTML("movie")}</div></section>
      <section class="section"${S.profile && S.profile.kids ? " hidden" : ""}><h2 class="section-title"><span class="st plain">Plateformes</span></h2><div class="ptiles">${PROVIDERS.map(([id, n, c]) =>
      provTile(id, n, c)).join("")}</div></section>`;
    fillGenreImages(rowsEl); refreshProvTiles(); addExtraProvTiles([...rowsEl.querySelectorAll(".ptiles")].pop());
    if (tmdbOn() && !(S.profile && S.profile.kids)) rowsEl.appendChild(studioSection("movie", true));
    $("#catSeg").addEventListener("click", (e) => { const b = e.target.closest("[data-t]"); if (!b) return;
      $("#catSeg").querySelectorAll("button").forEach((x) => x.classList.toggle("on", x === b));
      $("#catTiles").innerHTML = genreTilesHTML(b.dataset.t); fillGenreImages($("#catTiles")); });
  }

  // Live TV : toutes les catégories de chaînes
  async function screenLive() {
    if (!hasLive()) { location.replace("#/home"); return; }
    setTabs("live");
    const p = S.profile;
    app.innerHTML = topBar("Live TV") + `<div id="rows"></div>`;
    const rows = buildRows("tv").concat(buildRows("channel"));
    if (!rows.length) {
      $("#rows").innerHTML = `<div class="pad"><h2 class="lhead">Ajoute des chaînes</h2><p class="small muted" style="margin:4px 0 12px">Des listes gratuites et légales, avec le programme TV en direct. Un appui et c'est prêt.</p></div>
        ${liveSuggHTML()}<div class="pad" style="margin-top:14px"><button class="btn block" id="lAdd2">${ICON.plus} Ajouter ma propre liste M3U</button></div>`;
      $("#rows").querySelectorAll("[data-live]").forEach((b) => b.addEventListener("click", () => addLive(b.dataset.live, b.dataset.name)));
      $("#lAdd2").addEventListener("click", () => go("#/addon-add"));
      return;
    }
    $("#rows").innerHTML = `<div class="pad live-tools"><input class="field" id="lq" type="search" placeholder="Rechercher une chaîne" autocomplete="off">
        <button class="icon-btn" id="lAdd" aria-label="Ajouter une liste M3U">${ICON.plus}</button></div>
      <div class="chips pad" id="lcats"><button class="chip on" data-c="*">Toutes</button>${rows.map((r, i) => `<button class="chip" data-c="${i}">${esc(r.title)}</button>`).join("")}</div>
      <div class="ltiles pad" id="lgrid"><div class="empty small">Chargement des chaînes…</div></div>`;
    $("#lAdd").addEventListener("click", () => go("#/addon-add"));
    const all = []; const seen = new Set();
    const st = { c: "*", q: "" };
    const initials = (n) => esc(String(n).replace(/[^\p{L}\p{N} ]/gu, "").split(/\s+/).filter(Boolean).slice(0, 2).map((w) => w[0]).join("").toUpperCase() || "TV");
    const tile = (m) => `<button class="ltile" data-open="${esc(m.type)}|${esc(m.id)}" data-cn="${esc(chanKey(m.name))}" aria-label="${esc(m.name)}">
        <span class="llogo">${m.poster ? `<img src="${esc(m.poster)}" alt="" loading="lazy" decoding="async" onerror="this.replaceWith(Object.assign(document.createElement('i'),{textContent:'${initials(m.name)}'}))">` : `<i>${initials(m.name)}</i>`}</span>
        <b>${esc(m.name)}</b>${(() => { const e = nowNext(m); return e ? `<span class="lnow">${esc(e.now.t)}</span><span class="lbar"><i style="width:${e.pct}%"></i></span><span class="lnext">${hm(e.now.b)} · ${esc(e.next ? e.next.t : "")}</span>` : ""; })()}
        <span class="llive">● Direct</span></button>`;
    const draw = () => {
      const q = st.q.toLowerCase();
      const l = all.filter((x) => (st.c === "*" || x.cat === st.c) && (!q || x.m.name.toLowerCase().includes(q)));
      $("#lgrid").innerHTML = l.map((x) => tile(x.m)).join("") || `<div class="empty small">Aucune chaîne.</div>`;
    };
    $("#lq").addEventListener("input", (e) => { st.q = e.target.value; draw(); });
    $("#lcats").addEventListener("click", (e) => { const b = e.target.closest("[data-c]"); if (!b) return; st.c = b.dataset.c;
      document.querySelectorAll("#lcats .chip").forEach((c) => c.classList.toggle("on", c === b)); draw(); });
    await Promise.all(rows.map(async (r, i) => {
      try { (await catalog(r.a, r.c, r.extra)).forEach((m) => { if (!seen.has(m.id)) { seen.add(m.id); all.push({ m, cat: String(i) }); } }); } catch {}
    }));
    if (!$("#lgrid")) return;
    draw();
    $("#lgrid").insertAdjacentHTML("afterend", `<div class="pad" style="margin-top:18px"><h2 class="lhead">Suggestions de chaînes</h2></div>${liveSuggHTML()}<div style="height:20px"></div>`);
    $("#rows").querySelectorAll("[data-live]").forEach((b) => b.addEventListener("click", () => addLive(b.dataset.live, b.dataset.name)));
    // Programme TV : chargé une fois, puis mis à jour chaque minute tant que la page est ouverte
    loadEpg().then(() => { if ($("#lgrid")) draw(); });
    const tick = setInterval(() => { if (!$("#lgrid")) return clearInterval(tick); if (!document.hidden) draw(); }, 60000);
    // Logos officiels : recherche en arrière-plan, mise à jour des tuiles au fur et à mesure
    resolveLogos(all.map((x) => ({ name: x.m.name, logo: x.m.poster })), (c, url) => {
      all.forEach((x) => { if (chanKey(x.m.name) === chanKey(c.name)) x.m.poster = url; });
      document.querySelectorAll(`.ltile[data-cn="${chanKey(c.name)}"] .llogo`).forEach((el) => { el.innerHTML = `<img src="${esc(url)}" alt="">`; });
    });
  }

  // « Voir tout » d'une rangée
  async function screenCatalog(key) {
    setTabs("home");
    const row = String(key).startsWith("prov|") ? provRowFromKey(key) : String(key).startsWith("studio|") ? studioRow(...String(key).split("|").slice(1)) : String(key).startsWith("mood|") ? MOOD_CATS.filter((c) => "mood|" + c.id === key).map(moodRow)[0] : [...buildRows(null, true), ...buildRows("movie"), ...buildRows("series")].find((r) => r.key === key);
    app.innerHTML = header(row ? row.title : "Catalogue", `<button class="icon-btn" onclick="history.back()" aria-label="Retour">${ICON.back}</button>`, row ? rowIcon(row.title) : "")
      + `<h1 class="page-title st-title">${esc(row ? row.title : "Catalogue")}</h1><div class="grid" id="g" style="margin-top:8px"></div><div id="more" class="empty small">Chargement…</div>`;
    if (!row) { $("#more").textContent = "Catalogue introuvable."; return; }
    const ids = new Set(); let busy = false, end = false;
    const load = async () => {
      if (busy || end) return; busy = true;
      const extra = { ...row.extra }; if (ids.size && catSupports(row.c, "skip")) extra.skip = String(ids.size);
      let list = []; try { list = await catalog(row.a, row.c, extra); } catch { /* */ }
      const fresh = list.filter((m) => !ids.has(m.id)); fresh.forEach((m) => ids.add(m.id));
      $("#g").insertAdjacentHTML("beforeend", fresh.map(portraitHTML).join(""));
      if (!fresh.length || !catSupports(row.c, "skip")) { end = true; $("#more").textContent = ids.size ? "" : "Rien à afficher."; }
      busy = false;
      // Petit lot (catalogue Kids filtré) : le bas de page est encore visible, l'observateur ne se redéclenche pas tout seul
      const more = $("#more"); if (!end && more && more.getBoundingClientRect().top < innerHeight + 600) load();
    };
    new IntersectionObserver((e) => e[0].isIntersecting && load(), { rootMargin: "600px 0px" }).observe($("#more"));
    load();
  }

  /** Ma liste : filtres (Tout, Films, Séries, À voir, Vus), tri, compteur, badge « Vu ». */
  /** Petit bandeau en bas avec « Annuler » (5 s). */
  function undoSnack(msg, onUndo) {
    document.querySelectorAll(".usnack").forEach((n) => n.remove());
    const n = document.createElement("div"); n.className = "usnack"; n.setAttribute("role", "status");
    n.innerHTML = `<span>${esc(msg)}</span><button>Annuler</button>`;
    document.body.appendChild(n);
    const t = setTimeout(() => n.remove(), 5000);
    n.querySelector("button").addEventListener("click", () => { clearTimeout(t); n.remove(); onUndo(); });
  }
  function screenList() {
    setTabs("list");
    const st = LS.get("listui", { f: "all", sort: "recent" });
    let edit = false, q = "";
    const ago = (t) => { if (!t) return ""; const d = Math.floor((Date.now() - t) / 864e5); return d <= 0 ? "Ajouté aujourd'hui" : d === 1 ? "Ajouté hier" : d < 30 ? `Ajouté il y a ${d} j` : `Ajouté il y a ${Math.floor(d / 30)} mois`; };
    const norm = (v) => String(v || "").normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
    const seenItem = (x) => x.type === "movie" ? seenMovie(x.id) : false;
    let LIB = [], CONT = []; // Ma liste affichée (titres ajoutés et titres commencés), relue à chaque affichage
    const lastProg = (x) => startedOf(x, CONT);
    /** Carte paysage : image, titre, puis où on en est (temps restant, vu, ou date d'ajout). */
    const card = (x) => {
      const pr = lastProg(x), seen = seenItem(x), kind = x.type === "series" ? "Série" : "Film";
      const art = contArt({ metaId: x.id, background: x.background, poster: x.poster });
      const sub = pr && isNextEp(pr) ? `S${pr.season} · É${pr.episode} · Épisode suivant` : pr ? `${pr.season != null ? `S${pr.season} · É${pr.episode} · reste` : "Reste"} ${fmtMin(Math.max(1, (pr.duration - pr.position) / 60000))}` : [kind, ago(x.addedAt)].filter(Boolean).join(" · ");
      return `<div class="mlc"><button class="mlb" data-open="${esc(x.type)}|${esc(x.id)}" aria-label="${esc(x.name)}, ${esc(sub)}">
          <span class="mli"><span class="mlf">${esc(x.name)}</span>${art ? `<img src="${esc(art)}" alt="" loading="lazy" decoding="async" onerror="if(this.dataset.p!=1&&'${esc(x.poster || "")}'){this.dataset.p=1;this.src='${esc(x.poster || "")}'}else this.remove()">` : ""}
            ${seen ? '<span class="mlv">✓ Vu</span>' : ""}${pr && !isNextEp(pr) ? `<span class="mlp"><i style="width:${Math.max(4, Math.round(fraction(pr) * 100))}%"></i></span>` : ""}</span>
          <b>${esc(x.name)}</b><small>${esc(sub)}</small></button>
        ${edit ? `<button class="ldel" data-del="${esc(x.id)}" aria-label="Retirer ${esc(x.name)} de Ma liste">✕</button>` : ""}</div>`;
    };
    // Onglets « Ma liste » / « Téléchargements » (téléchargements : appli téléphone seulement)
    // Appli téléphone trop ancienne : les téléchargements demandent l'appli 1.0.322 ou plus récente
    const oldShell = !DLP() && window.Capacitor && Capacitor.isNativePlatform && Capacitor.isNativePlatform() && /^(ios|android)$/.test(Capacitor.getPlatform());
    const tabsHTML = () => { if (!DLP()) return oldShell ? `<div class="pad"><div class="card small dl-old"><b>Téléchargements</b> : installe la dernière version de l'appli TVO (${Capacitor.getPlatform() === "ios" ? "fichier TVO-iOS.ipa avec ESign" : "mise à jour proposée à l'ouverture"}) pour télécharger des films et des séries. Appli installée : 1.0.${SHELL}.</div></div>` : ""; const n = dlMine().filter((d) => d.state !== "expired").length, run = dlMine().filter((d) => d.state === "running" || d.state === "waiting").length;
      return `<div class="ltabs pad" role="tablist"><button role="tab" class="${st.tab !== "dl" ? "on" : ""}" data-tab="list">${ICON.heart}Ma liste</button><button role="tab" class="${st.tab === "dl" ? "on" : ""}" data-tab="dl">${I_DL}Téléchargements${n ? ` <small class="${run ? "run" : ""}">${n}</small>` : ""}</button></div>`; };
    const bindTabs = () => app.querySelectorAll("[data-tab]").forEach((b) => b.addEventListener("click", () => { st.tab = b.dataset.tab; LS.set("listui", st); edit = false; draw(); window.scrollTo(0, 0); }));
    let dlT = 0;
    const onDl = (ev) => { if (!document.body.contains(app.querySelector(".ltabs"))) return window.removeEventListener("tvo-dl", onDl);
      const prog = ev && ev.detail === "progress";
      if (prog) { if (st.tab === "dl") { const b = $("#dlBox"); if (b) dlPatch(b); } return; }
      clearTimeout(dlT); dlT = setTimeout(() => { if (st.tab === "dl") { const y = window.scrollY; dlView.fresh = true; draw(); window.scrollTo(0, y); } else { const t = app.querySelector(".ltabs"); if (t) t.outerHTML = tabsHTML(); bindTabs(); } }, 250); };
    window.addEventListener("tvo-dl", onDl);
    if (DLP()) { dlPurge(); dlWatch(); }
    const drawDl = () => {
      app.innerHTML = topBar("") + `<div class="lhead pad"><div><h1 class="page-title">Ma liste</h1><span class="small muted">Téléchargements sur ce téléphone</span></div></div>${tabsHTML()}<div id="dlBox"></div>`;
      bindTabs(); dlView($("#dlBox"));
    };
    const draw = () => {
      if (DLP() && st.tab === "dl") return drawDl();
      CONT = continueWatching(); LIB = myList(CONT);
      let l = [...LIB];
      if (st.f === "movie" || st.f === "series") l = l.filter((x) => x.type === st.f);
      const todo = (x) => !seenItem(x) && !lastProg(x);
      if (st.f === "todo") l = l.filter(todo);
      if (st.f === "seen") l = l.filter(seenItem);
      if (st.f === "started") l = l.filter((x) => lastProg(x));
      if (q) l = l.filter((x) => norm(x.name).includes(norm(q)));
      if (st.f === "started") l.sort((a, b) => (lastProg(b).updatedAt || 0) - (lastProg(a).updatedAt || 0));
      if (st.sort === "az") l.sort((a, b) => String(a.name).localeCompare(String(b.name), "fr"));
      const n = (f) => f === "all" ? LIB.length : f === "todo" ? LIB.filter(todo).length : f === "seen" ? LIB.filter(seenItem).length
        : f === "started" ? LIB.filter((x) => lastProg(x)).length : LIB.filter((x) => x.type === f).length;
      const chips = [["all", "Tout"], ["started", "En cours"], ["todo", "À voir"], ["movie", "Films"], ["series", "Séries"], ["seen", "Vus"]].filter(([k]) => k === "all" || n(k));
      if (!chips.some(([k]) => k === st.f)) st.f = "all";
      const pool = LIB.filter((x) => !seenItem(x));
      const cont = st.f === "all" && !edit && !q ? CONT.filter((x) => x.type === "movie" || x.type === "series") : [];
      const sum = [`${n("movie")} film${n("movie") > 1 ? "s" : ""}`, `${n("series")} série${n("series") > 1 ? "s" : ""}`, isDesk() && n("started") ? `${n("started")} en cours` : "", isDesk() && n("seen") ? `${n("seen")} vu${n("seen") > 1 ? "s" : ""}` : ""].filter(Boolean).join(" · ");
      app.innerHTML = topBar("") + (LIB.length ? `
        <div class="lhead pad"><div><h1 class="page-title">Ma liste</h1><span class="small muted">${sum}</span></div>
          <span class="lacts">${pool.length > 2 && !edit ? `<button class="lbtn" id="lRand">Au hasard</button>` : ""}<button class="lbtn ${edit ? "on" : ""}" id="lEdit">${edit ? "Terminé" : "Modifier"}</button></span></div>${tabsHTML()}
        ${LIB.length >= 6 ? `<div class="pad lsearch">${ICON.search}<input id="lQ" type="search" placeholder="Chercher dans ma liste" value="${esc(q)}" autocomplete="off" enterkeyhint="search"></div>` : ""}
        <div class="chips lchips">${chips.map(([k, t]) => `<button class="chip ${st.f === k ? "on" : ""}" data-f="${k}">${t} <small>${n(k)}</small></button>`).join("")}</div>
        ${cont.length ? `<section class="section lcont"><h2 class="section-title"><span class="st plain">Reprendre</span></h2><div class="row">${cont.map(contCard).join("")}</div></section>` : ""}
        <div class="pad lsortbar"><h2>${edit ? "Touche ✕ pour retirer" : `${l.length} titre${l.length > 1 ? "s" : ""}`}</h2>
          <div class="lseg" role="group" aria-label="Trier"><button class="${st.sort !== "az" ? "on" : ""}" data-sort="recent">Récents</button><button class="${st.sort === "az" ? "on" : ""}" data-sort="az">A → Z</button></div></div>
        ${l.length ? `<div class="mlg ${edit ? "editing" : ""}">${l.map(card).join("")}</div>`
          : `<div class="empty"><h2>Rien ici</h2>${q ? "Aucun titre ne correspond à ta recherche." : "Aucun titre dans ce filtre."}</div>`}`
        : `<h1 class="page-title">Ma liste</h1>${tabsHTML()}<div class="empty lempty"><span class="lempty-ic">${ICON.heart}</span><h2>Ta liste est vide</h2><p>Ouvre un film ou une série et appuie sur « Ma liste » pour le retrouver ici.</p><a class="btn primary" href="#/home">Découvrir des titres</a></div>`);
      bindTabs();
      app.querySelectorAll("[data-f]").forEach((b) => b.addEventListener("click", () => { st.f = b.dataset.f; LS.set("listui", st); draw(); }));
      app.querySelectorAll("[data-sort]").forEach((b) => b.addEventListener("click", () => { st.sort = b.dataset.sort; LS.set("listui", st); draw(); }));
      const qi = $("#lQ"); if (qi) qi.addEventListener("input", () => { q = qi.value.trim(); const pos = qi.selectionStart; draw(); const n2 = $("#lQ"); if (n2) { n2.focus(); try { n2.setSelectionRange(pos, pos); } catch {} } });
      const rnd = $("#lRand"); if (rnd) rnd.addEventListener("click", (e) => { e.stopPropagation(); const x = pool[Math.floor(Math.random() * pool.length)]; if (x) go(`#/title/${enc(x.type)}/${enc(x.id)}`); });
      const ed = $("#lEdit"); if (ed) ed.addEventListener("click", () => { edit = !edit; draw(); });
      app.querySelectorAll("[data-del]").forEach((b) => b.addEventListener("click", (e) => {
        e.stopPropagation(); const x = LIB.find((y) => y.id === b.dataset.del); if (!x) return;
        // Titre commencé : il quitte aussi « Continuer à regarder », sinon il resterait affiché
        const lib0 = S.lib, pr = lastProg(x), old = pr ? S.prog.filter((p) => p.metaId === pr.metaId) : [], was = inLib(x.id);
        if (was) toggleLib(x); if (pr) removeStarted(pr.metaId);
        if (LIB.length < 2) edit = false; draw();
        undoSnack(`« ${x.name} » retiré`, () => {
          const t = Date.now();
          if (was && !inLib(x.id)) { toggleLib(x); S.lib = lib0; saveLib(); }
          if (old.length) { const back = [...old].sort((p, q) => p.updatedAt - q.updatedAt).map((p, i) => ({ ...p, updatedAt: t + i })); S.prog = [...back.reverse(), ...S.prog.filter((p) => p.metaId !== pr.metaId)]; saveProg(); }
          if (curHash() === "#/list") draw();
        });
      }));
      if (edit) app.querySelectorAll(".mlg .mlb").forEach((c) => c.addEventListener("click", (e) => { e.preventDefault(); e.stopImmediatePropagation(); }, true));
      app.querySelectorAll("[data-resume]").forEach((b) => b.addEventListener("click", () => {
        const [t, m, v] = b.dataset.resume.split("|"); go(`#/sources/${enc(t)}/${enc(m)}/${enc(v)}`);
      }));
    };
    draw();
    kidsWarm(() => { if (curHash() === "#/list" && !edit && !q) draw(); });
  }

  /** Recherche vide : recherches récentes, idées de recherche, genres et tendances. */
  function searchHome(res, pickQ) {
    const hist = LS.get("qhist", []);
    const genres = [["Action", "movie", "Action"], ["Comédie", "movie", "Comedy"], ["Animation", "movie", "Animation"], ["Horreur", "movie", "Horror"],
      ["Science-fiction", "movie", "Sci-Fi"], ["Romance", "movie", "Romance"], ["Thriller", "movie", "Thriller"], ["Documentaire", "movie", "Documentary"]]
      .filter(([, t, g]) => (TMDB.MOVIE || {})[g] && (!(S.profile && S.profile.kids) || KIDS_GENRES.includes(g)));
    res.innerHTML = `${hist.length ? `<section class="section"><h2 class="section-title"><span class="st plain">Recherches récentes</span><button class="linkbtn" id="qClear">Effacer</button></h2>
        <div class="qchips pad">${hist.map((h) => `<button class="qchip" data-q="${esc(h)}">${ICON.search}<span>${esc(h)}</span></button>`).join("")}</div></section>` : ""}
      <section class="section" id="qIdeas" hidden><h2 class="section-title"><span class="st plain">Idées de recherche</span></h2><div class="qchips pad" id="qIdeasL"></div></section>
      ${genres.length ? `<section class="section"><h2 class="section-title"><span class="st plain">Par genre</span></h2><div class="qchips pad">${genres.map(([l, t, g]) =>
        `<a class="qchip g" href="#/genre/${t}/${enc(g)}">${esc(l)}</a>`).join("")}</div></section>` : ""}
      <section class="section" id="qActors" hidden><h2 class="section-title"><span class="st plain">Acteurs et actrices du moment</span></h2><div class="row ppl-row" id="qActorsR"></div></section>
      <section class="section" id="qTrend" hidden><h2 class="section-title"><span class="st plain">Tendances en ce moment</span></h2><div class="row" id="qTrendR"></div></section>`;
    res.querySelectorAll("[data-q]").forEach((b) => b.addEventListener("click", () => pickQ(b.dataset.q)));
    const qc = $("#qClear"); if (qc) qc.addEventListener("click", () => { LS.set("qhist", []); searchHome(res, pickQ); });
    if (!tmdbOn()) return;
    tget("/person/popular").then((d) => {
      const l = (d.results || []).filter((x) => x.profile_path).slice(0, 15), box = $("#qActorsR"); if (!box) return;
      box.innerHTML = l.map((pp) => `<a class="bubble" href="#/person/${enc(String(pp.id))}">${faceHTML(timg(pp.profile_path, "w185"))}<b>${esc(pp.name)}</b></a>`).join("");
      $("#qActors").hidden = !l.length;
    }).catch(() => {});
    tget("/trending/all/day").then((d) => {
      const l = (d.results || []).filter((o) => (o.media_type === "movie" || o.media_type === "tv") && featured(o));
      const ideas = $("#qIdeasL"), tr = $("#qTrendR"); if (!ideas || !tr) return;
      ideas.innerHTML = l.slice(0, 8).map((o) => `<button class="qchip i" data-q="${esc(o.title || o.name)}">${ICON.trend || ICON.search}<span>${esc(o.title || o.name)}</span></button>`).join("");
      ideas.querySelectorAll("[data-q]").forEach((b) => b.addEventListener("click", () => pickQ(b.dataset.q)));
      $("#qIdeas").hidden = !l.length;
      tr.innerHTML = l.map((o) => tpreview(o, o.media_type === "tv" ? "series" : "movie")).filter((m) => m && m.poster).map(posterHTML).join("");
      $("#qTrend").hidden = !tr.innerHTML;
    }).catch(() => {});
  }
  /** Recherche (utilisée dans la page Découvrir) : résultats films, séries, sagas, acteurs. */
  function bindSearch(q, res, opts) {
    let timer, seq = 0;
    const run = async () => {
      const v = q.value.trim(); sessionStorage.setItem("tvo.q", v);
      const my = ++seq;
      if (v.length < 2) { opts.empty(); return; }
      opts.active();
      res.innerHTML = `<div class="empty">Recherche…</div>`;
      const cats = [];
      catalogAddons().forEach((a) => a.manifest.catalogs.filter((c) => catSupports(c, "search") && catOnlyRequires(c, "search")).forEach((c) => cats.push({ a, c })));
      const out = await Promise.all(cats.map(async ({ a, c }) => {
        try { return { title: a.manifest.id === "tvo.freetv.fr" || a.manifest.id.startsWith("tvo.m3u.") ? c.name : ["com.linvo.cinemeta", "tmdb"].includes(a.manifest.id) ? typeLabel(c.type) : `${c.name} · ${a.manifest.name}`, list: await catalog(a, c, { search: v }) }; }
        catch { return { list: [] }; }
      }));
      let people = [];
      if (tmdbOn()) try { people = ((await tget("/search/person", { query: v })).results || []).filter((x) => x.profile_path && x.popularity > 0.5).slice(0, 15); } catch { /* */ }
      let sagas = [];
      if (tmdbOn() && !(S.profile && S.profile.kids)) try {
        // 1) sagas dont le nom correspond ; 2) saga des films trouvés (« Harry Potter à l'école des sorciers » → saga Harry Potter)
        const [byName, movies] = await Promise.all([tget("/search/collection", { query: v }).catch(() => ({})), tget("/search/movie", { query: v }).catch(() => ({}))]);
        const viaMovies = await Promise.all(((movies.results || []).slice(0, 6)).map((m) => tget(`/movie/${m.id}`).then((d) => d.belongs_to_collection || null).catch(() => null)));
        const map = new Map();
        [...viaMovies.filter(Boolean), ...(byName.results || [])].forEach((x) => { if (x && x.id && (x.backdrop_path || x.poster_path) && !map.has(x.id)) map.set(x.id, x); });
        sagas = [...map.values()].slice(0, 12);
      } catch { /* */ }
      if (my !== seq) return;
      const found = out.filter((x) => x.list.length);
      if (found.length || people.length || sagas.length) { const h = LS.get("qhist", []).filter((x) => x.toLowerCase() !== v.toLowerCase()); h.unshift(v); LS.set("qhist", h.slice(0, 8)); }
      const ppl = people.length ? `<section class="section"><h2 class="section-title"><span>Acteurs et actrices</span></h2><div class="row ppl-row">${people.map((pp) =>
        `<a class="bubble" href="#/person/${enc(String(pp.id))}">${faceHTML(timg(pp.profile_path, "w185"))}<b>${esc(pp.name)}</b>${pp.known_for && pp.known_for[0] ? `<small>${esc(pp.known_for[0].title || pp.known_for[0].name || "")}</small>` : ""}</a>`).join("")}</div></section>` : "";
      const sg = sagas.length ? `<section class="section"><h2 class="section-title"><span class="st">Sagas et collections</span></h2><div class="row colrow">${sagas.map((r) => colCard({ id: r.id, n: r.name, b: timg(r.backdrop_path || r.poster_path, "w780") })).join("")}</div></section>` : "";
      res.innerHTML = (found.length || people.length || sagas.length) ? sg + ppl + found.map((x) => `<section class="section"><h2 class="section-title"><span>${esc(x.title)}</span></h2>
        <div class="row">${x.list.map(posterHTML).join("")}</div></section>`).join("")
        : `<div class="empty"><h2>Aucun résultat</h2>Essaie un autre titre, en anglais ou en français.</div>`;
    };
    q.addEventListener("input", () => { clearTimeout(timer); timer = setTimeout(run, 400); });
    q.addEventListener("keydown", (e) => { if (e.key === "Enter") { q.blur(); run(); } });
    return run;
  }
  /** « Recherche » et « Découvrir » ne font plus qu'une seule page. */
  function screenSearch() { return (S.profile && S.profile.kids) ? screenKidsSearch() : screenDiscover(false); }
  /** Recherche d'un profil enfant : seulement des films et séries pour les 0 à 8 ans (kidsRatingOk). */
  function screenKidsSearch() {
    setTabs("search");
    app.innerHTML = topBar("Recherche") + `<div class="pad"><div class="search-box">${ICON.search}
      <input class="field" id="q" type="search" enterkeyhint="search" placeholder="Un dessin animé, un film…" autocomplete="off" autocorrect="off"></div></div>
      <div id="kRes"></div>`;
    const q = $("#q"), res = $("#kRes");
    const OK = [16, 10751, 10762], NO = [27, 53, 80, 10749, 10752, 10768];
    const safe = (o) => (o.genre_ids || []).some((g) => OK.includes(g)) && !(o.genre_ids || []).some((g) => NO.includes(g)) && !o.adult;
    const row = (t, l) => l.length ? `<section class="section"><h2 class="section-title"><span class="st plain">${esc(t)}</span></h2><div class="row">${l.map(posterHTML).join("")}</div></section>` : "";
    const home = async () => {
      res.innerHTML = `<p class="pad small muted">Tape le nom d'un dessin animé ou d'un film.</p>`;
      if (!tmdbOn()) return;
      try {
        const [mv, tv] = await Promise.all([kidsCatalog(tcat("movie", "kids_anim", ""), {}), kidsCatalog(tcat("series", "kids_tv", ""), {})]);
        if (q.value.trim().length >= 2) return;
        res.innerHTML += row("Films d'animation", mv.filter((m) => m.poster)) + row("Dessins animés", tv.filter((m) => m.poster));
      } catch { /* */ }
    };
    let timer, seq = 0;
    const run = async () => {
      const v = q.value.trim(), my = ++seq;
      if (v.length < 2) return home();
      res.innerHTML = `<div class="empty">Recherche…</div>`;
      try {
        const [mv, tv] = await Promise.all([tget("/search/movie", { query: v, include_adult: "false" }).catch(() => ({})), tget("/search/tv", { query: v, include_adult: "false" }).catch(() => ({}))]);
        const [films, series] = await Promise.all([[mv, "movie"], [tv, "series"]].map(([d, t]) => filterKids((d.results || []).filter(safe).map((o) => tpreview(o, t)).filter((m) => m && m.poster))));
        if (my !== seq) return;
        res.innerHTML = films.length || series.length ? row("Films", films) + row("Dessins animés et séries", series)
          : `<div class="empty"><h2>Aucun résultat</h2>Essaie un autre nom.</div>`;
      } catch { res.innerHTML = `<div class="empty"><h2>Recherche impossible</h2>Réessaie dans un instant.</div>`; }
    };
    q.addEventListener("input", () => { clearTimeout(timer); timer = setTimeout(run, 400); });
    q.addEventListener("keydown", (e) => { if (e.key === "Enter") { q.blur(); run(); } });
    home();
  }

  async function screenGenre(type, genre) {
    setTabs(type === "series" ? "series" : "movies");
    const kids = !!(S.profile && S.profile.kids);
    if (!kids && tmdbOn() && (genre in TMDB.MOVIE || genre in TMDB.TV)) {
      const c = (GENRE_TILES.find(([g]) => g === genre) || [])[1];
      return screenUniverse({ key: "gen_" + genre, eyebrow: "Catégorie", name: genreLabel(genre), type, color: c });
    }
    app.innerHTML = header(`${genreLabel(genre)} · ${typeLabel(type)}`, backBtn()) + `<h1 class="page-title st-title">${esc(genreLabel(genre))}</h1><div class="grid" id="g" style="margin-top:8px"></div><div id="more" class="empty small">Chargement…</div>`;
    const tpop = kids && tmdbOn() ? TMDB.addon.manifest.catalogs.find((c) => c.type === type && c.id === "popular") : null;
    const src = tpop ? { a: TMDB.addon, c: tpop } : genreSource(type);
    if (!src) { $("#more").textContent = "Aucun add-on ne propose de tri par genre."; return; }
    const ids = new Set(); let busy = false, end = false;
    const g = $("#g"), more = $("#more");
    const load = async () => {
      if (busy || end) return; busy = true;
      const extra = { genre }; if (tpop) extra.kids = "1"; if (ids.size && catSupports(src.c, "skip")) extra.skip = String(ids.size);
      let list = [];
      try { list = await catalog(src.a, src.c, extra); } catch { /* */ }
      const fresh = list.filter((m) => !ids.has(m.id)); fresh.forEach((m) => ids.add(m.id));
      g.insertAdjacentHTML("beforeend", fresh.map(posterHTML).join(""));
      if (!fresh.length || !catSupports(src.c, "skip")) { end = true; more.textContent = ids.size ? "" : "Rien à afficher."; }
      busy = false;
    };
    const io = new IntersectionObserver((e) => e[0].isIntersecting && load(), { rootMargin: "600px 0px" });
    io.observe(more);
    load();
  }

  function resumeTarget(m) {
    if (m.type !== "series" || !m.episodes.length) {
      const vid = m.defaultVideoId || (m.videos.length === 1 ? m.videos[0].id : m.id);
      return { vid, prog: S.prog.find((p) => p.videoId === vid) };
    }
    const last = S.prog.filter((p) => p.metaId === m.id).sort((a, b) => b.updatedAt - a.updatedAt)[0];
    const eps = m.episodes;
    if (!last) { const f = eps.find((e) => (e.season || 0) > 0) || eps[0]; return { vid: f.id, prog: null }; }
    if (!finished(last)) return { vid: last.videoId, prog: last };
    const i = eps.findIndex((e) => e.id === last.videoId);
    const next = eps[i + 1] || eps[Math.max(0, i)];
    return { vid: next.id, prog: S.prog.find((p) => p.videoId === next.id) };
  }

  const stars = (r) => { const n = Math.round((parseFloat(r) || 0) / 2); return n ? "★".repeat(n) + "☆".repeat(5 - n) : ""; };
  // ------------------------------------------------------------------ Fiche film / série (structure inspirée de Nuvio)
  const fmtRuntime = (r) => { const n = parseInt(r, 10); if (!n) return r || ""; return n >= 60 ? `${Math.floor(n / 60)} h ${String(n % 60).padStart(2, "0")} min`.replace(" 00 min", "") : `${n} min`; };
  const ytThumb = (k) => `https://i.ytimg.com/vi/${encodeURIComponent(k)}/hqdefault.jpg`;
  const VTYPE = { Trailer: "Bandes-annonces", Teaser: "Teasers", Clip: "Extraits", Featurette: "Making-of", "Behind the Scenes": "Coulisses", Bloopers: "Bêtisier", "Opening Credits": "Génériques" };
  function playTrailerKey(key, name) {
    const box = document.createElement("div"); box.className = "tr-sheet";
    box.innerHTML = `<button class="tr-close" data-x aria-label="Fermer la vidéo"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round"><path d="M6 6l12 12M18 6 6 18"/></svg></button>
      <div class="tr-card"><div class="tr-top"><b>${esc(name || "Bande-annonce")}</b></div>
      <div class="tr-frame"><iframe src="${esc(ytSrc(key))}" allow="autoplay; encrypted-media; picture-in-picture; fullscreen" allowfullscreen referrerpolicy="strict-origin-when-cross-origin"></iframe></div>
      <a class="tr-yt" href="https://www.youtube.com/watch?v=${encodeURIComponent(key)}" target="_blank" rel="noopener">Ça ne se lance pas ? Ouvrir dans YouTube</a></div>`;
    document.body.appendChild(box);
    const close = () => { box.remove(); window.removeEventListener("popstate", close); };
    box.addEventListener("click", (e) => { if (e.target === box || e.target.closest("[data-x]")) close(); });
    window.addEventListener("popstate", close);
  }
  /** Profil Kids, dernière barrière : quel que soit le chemin qui mène à la fiche ou à la lecture. */
  const kidsRefused = async (m, type) => kidsNow() && (await kidsCheck({ type: m.type || type, id: m.tmdbId ? `tmdb:${m.type || type}:${m.tmdbId}` : String(m.id), name: m.name, releaseInfo: m.releaseInfo })) !== true;
  const KIDS_NO = `<div class="empty"><h2>Pas pour ce profil</h2>Ce titre n'est pas classé pour les enfants de 8 ans et moins.</div>`;
  async function screenTitle(type, id) {
    setTabs(null);
    app.innerHTML = `<div class="dt-hero nv-hero skeleton"></div><div class="empty">Chargement…</div>`;
    const m = await meta(type, id);
    if (!m) { app.innerHTML = header("", `<button class="icon-btn" onclick="history.back()">${ICON.back}</button>`) + `<div class="empty"><h2>Fiche introuvable</h2>Aucun add-on n'a pu fournir ce titre.</div>`; return; }
    if (await kidsRefused(m, type)) { app.innerHTML = header("", `<button class="icon-btn" onclick="history.back()" aria-label="Retour">${ICON.back}</button>`) + KIDS_NO; return; }
    const { vid, prog } = resumeTarget(m);
    const tv = m.videos.find((v) => v.id === vid);
    const started = prog && !finished(prog) && fraction(prog) > 0.02;
    const label = started ? (tv && tv.season != null ? `Reprendre · É${tv.episode}` : "Reprendre")
      : (tv && tv.season != null ? `Lire · S${tv.season} É${tv.episode}` : "Lire");
    const seasons = [...new Set(m.episodes.map((e) => e.season))];
    let season = tv && tv.season != null ? tv.season : seasons.find((x) => x > 0) ?? seasons[0];
    const x = m.extra || {};
    const series = m.type === "series";
    const desk = isDesk();
    const heroImg = m.background || m.poster; // image du film (sans texte de préférence), l'affiche seulement en secours
    const year = (m.releaseInfo || "").slice(0, 4);
    const dirLabel = series ? "Création" : "Réalisation";
    const dirs = (m.people || []).filter((p) => p.dir).map((p) => p.name);
    const directors = dirs.length ? dirs : (m.director || []);
    // Logo manquant ou cassé : le titre du film en texte stylé à la place (jamais de cadre vide)
    const titleTxt = (cls) => `<h1 class="${cls}-t${longCls(m.name)}">${esc(m.name)}</h1>`;
    const logoImg = (cls) => m.logo ? `<img class="${cls}" src="${esc(m.logo)}" alt="" onerror="this.outerHTML=this.dataset.fb" data-fb="${esc(titleTxt(cls))}">` : titleTxt(cls);
    const row = (k, v) => v ? `<div class="nv-kv"><span>${k}</span><b>${esc(String(v))}</b></div>` : "";

    app.innerHTML = `
      <div class="nv-top" id="nvTop"><button class="nv-tb" onclick="history.back()" aria-label="Retour">${ICON.back}</button>
        <span class="nv-tlogo">${m.logo ? `<img src="${esc(m.logo)}" alt="" onerror="this.outerHTML=this.dataset.fb" data-fb="${esc(`<b>${esc(m.name)}</b>`)}">` : `<b>${esc(m.name)}</b>`}</span>
        <button class="nv-tb" id="libTop" aria-label="Ma liste">${inLib(m.id) ? ICON.check : ICON.plus}</button></div>
      <div class="dt-hero nv-hero">
        <img src="${esc(heroImg || "")}" alt="" onerror="this.style.display='none'">
        <div class="shade"></div>
        <button class="icon-btn round floating-back" onclick="history.back()" aria-label="Retour">${ICON.back}</button>
        <div class="nv-hinfo">${logoImg("nv-logo")}
          ${(m.genres || []).length ? `<p class="nv-genres">${(m.genres || []).slice(0, 3).map(genreLabel).map(esc).join(" • ")}</p>` : ""}</div>
      </div>
      <div class="nv-body">
        <div class="nv-cta">
          <button class="nv-play" id="play">${ICON.play}<span>${esc(label)}</span></button>
          <button class="nv-rb ${prog && finished(prog) ? "on" : ""}" id="seen" aria-label="Marquer comme vu">${I_CHECKC}</button>
          <button class="nv-rb" id="lib" aria-label="Ma liste">${inLib(m.id) ? ICON.check : I_PLUS}</button>
          <button class="nv-rb nv-white" id="more" aria-label="Plus d'options"><svg viewBox="0 0 24 24" fill="currentColor"><circle cx="12" cy="5" r="2.2"/><circle cx="12" cy="12" r="2.2"/><circle cx="12" cy="19" r="2.2"/></svg></button>
        </div>
        ${started ? `<div class="nv-prog"><i style="width:${Math.round(fraction(prog) * 100)}%"></i></div>` : ""}
        ${m.type === "movie" && DLP() ? `<button class="nv-dl" id="dlBtn">${dlBtnInner(resumeTarget(m).vid)}</button>` : ""}
        <div class="nv-facts">${year ? `<b>${esc(year)}</b>` : ""}${series && x.seasons ? `<b>${x.seasons} saison${x.seasons > 1 ? "s" : ""}</b>` : m.runtime ? `<b>${esc(fmtRuntime(m.runtime))}</b>` : ""}${x.cert ? `<span class="nv-cert">${esc(x.cert)}</span>` : ""}</div>
        ${x.tmdb || m.imdbRating ? `<div class="nv-rates">${m.imdbRating ? `<span class="nv-r imdb"><i>IMDb</i>${esc(m.imdbRating)}</span>` : ""}${x.tmdb ? `<span class="nv-r tmdb"><i>TMDB</i>${x.tmdb}</span>` : ""}</div>` : ""}
        ${directors.length ? `<p class="nv-line"><span>${dirLabel} :</span> ${esc(directors.slice(0, 2).join(", "))}</p>` : ""}
        ${m.writers && m.writers.length ? `<p class="nv-line"><span>Scénariste${m.writers.length > 1 ? "s" : ""} :</span> ${esc(m.writers.join(", "))}</p>` : ""}
        ${m.description ? `<p class="nv-desc clamp" id="desc">${esc(m.description)}</p><button class="nv-moretxt" id="descMore">Afficher plus ▾</button>` : ""}
      </div>
      ${seasons.length ? `<section class="nv-sec" id="nvEps"></section>` : ""}
      ${m.people && m.people.length ? `<section class="nv-sec"><h2 class="nv-h">Casting</h2><div class="nv-row">${m.people.map((pp) => `<a class="nv-cast" href="#/person/${enc(pp.id)}">${faceHTML(pp.photo)}
          <b>${esc(pp.name)}</b>${pp.role ? `<small>${esc(pp.role)}</small>` : ""}</a>`).join("")}</div></section>` : ""}
      ${(m.companies = (m.companies || []).filter((c) => c.key)).length && !(S.profile && S.profile.kids) ? `<section class="nv-sec"><h2 class="nv-h">${m.companies.some((c) => c.key.startsWith("net_")) ? "Chaînes et productions" : "Productions"}</h2><div class="nv-row nv-makers">${m.companies.map((c) => makerCard(c, series ? "series" : "movie")).join("")}</div></section>` : ""}
      <section class="nv-sec" id="nvVids" hidden></section>
      <section class="nv-sec"><h2 class="nv-h">Détails ${series ? "de la série" : "du film"}</h2><div class="nv-kvs">
        ${row("Statut", x.statusFr)}${row(series ? "Première diffusion" : "Date de sortie", x.date || m.releaseInfo)}
        ${series ? row("Saisons", x.seasons) + row("Épisodes", x.episodes) : row("Durée", m.runtime ? fmtRuntime(m.runtime) : null)}
        ${row("Classification", x.cert)}${row("Pays d'origine", x.countryName || x.country)}${row("Langue originale", x.langName || x.lang)}
      </div></section>
      <div id="dtSaga"></div>
      <div id="dtSim"></div>
      <p class="dt-tmdb">Données fournies par TMDB</p>`;

    // Barre du haut qui apparaît en défilant (retour, logo, Ma liste)
    const top = $("#nvTop"); const heroEl = app.querySelector(".nv-hero");
    // Hauteur de l'affiche lue une seule fois par image (et pas à chaque pixel de défilement : évitait de petites saccades)
    let heroH = heroEl ? heroEl.offsetHeight : 0, nvRaf = 0;
    const onScroll = () => { if (!document.body.contains(top)) return window.removeEventListener("scroll", onScroll);
      if (nvRaf) return; nvRaf = requestAnimationFrame(() => { nvRaf = 0; top.classList.toggle("on", window.scrollY > heroH - 120); }); };
    window.addEventListener("resize", () => { if (heroEl && document.body.contains(heroEl)) heroH = heroEl.offsetHeight; }, { passive: true });
    window.addEventListener("scroll", onScroll, { passive: true }); onScroll();

    // Épisodes (séries) : saisons en pastilles, épisodes en liste
    const drawEps = () => {
      const box = $("#nvEps"); if (!box) return;
      const eps = m.episodes.filter((e) => e.season === season);
      const epBg = m.background || m.poster || ""; // image de la série si l'épisode n'a pas sa propre image (ou si elle ne charge pas)
      box.innerHTML = `<h2 class="nv-h">Épisodes</h2><div class="snum">${seasons.map((s2) => `<button class="${s2 === season ? "on" : ""}" data-s="${s2}">${s2 === 0 ? "Bonus" : "Saison " + s2}</button>`).join("")}</div>
        <div class="eplist">${eps.map((e) => {
          const p = S.prog.find((q) => q.videoId === e.id);
          return `<button class="ep" data-v="${esc(e.id)}"><span class="th${e.thumbnail ? "" : " nost"}"${epBg ? ` style="background-image:url('${esc(epBg)}')"` : ""}>${e.thumbnail ? `<img src="${esc(e.thumbnail)}" alt="" loading="lazy" decoding="async" onerror="this.parentNode.classList.add('nost');this.remove()">` : ""}
              <span class="pl">${ICON.play}</span>${p && p.position > 0 ? `<span class="bar"><i style="width:${Math.round(fraction(p) * 100)}%"></i></span>` : ""}</span>
            <span class="tx"><b>${e.episode ?? "?"}. ${esc(e.title || "Épisode " + (e.episode ?? ""))}</b>
              <small>${p && finished(p) ? "Vu · " : ""}${e.released ? new Date(e.released).toLocaleDateString("fr-FR") : ""}</small>
              ${e.overview ? `<span class="ov">${esc(e.overview)}</span>` : ""}</span>${DLP() ? `<span class="ep-dl" role="button" aria-label="Télécharger l'épisode" data-dlep="${esc(e.id)}">${dlBadge(e.id)}</span>` : ""}</button>`;
        }).join("")}</div>`;
      box.querySelectorAll("[data-s]").forEach((b) => b.addEventListener("click", () => { season = Number(b.dataset.s); drawEps(); }));
      box.querySelectorAll("[data-v]").forEach((b) => b.addEventListener("click", () => go(`#/sources/${enc(m.type)}/${enc(m.id)}/${enc(b.dataset.v)}`)));
      box.querySelectorAll("[data-dlep]").forEach((b) => b.addEventListener("click", (e) => { e.stopPropagation(); e.preventDefault(); dlChoose(m, b.dataset.dlep); }));
      const sn = box.querySelector(".snum"), on = box.querySelector(".snum .on"); if (sn && on) sn.scrollLeft = on.offsetLeft - (sn.clientWidth - on.offsetWidth) / 2; // seulement la rangée de saisons, jamais la page
    };
    drawEps(); bindMakers(app);
    const dlb = $("#dlBtn"); if (dlb) dlb.addEventListener("click", () => dlChoose(m, resumeTarget(m).vid));
    const dlRefresh = () => {
      if (!document.body.contains(app.querySelector(".nv-body"))) return window.removeEventListener("tvo-dl", dlRefresh);
      const b = $("#dlBtn"); if (b) b.innerHTML = dlBtnInner(resumeTarget(m).vid);
      app.querySelectorAll("[data-dlep]").forEach((x) => { x.innerHTML = dlBadge(x.dataset.dlep); });
    };
    window.addEventListener("tvo-dl", dlRefresh);

    // Vidéos (bandes-annonces, teasers, extraits…) en français, avec un sélecteur de type
    if (m.tmdbId && tmdbOn()) tget(`/${m.tmdbKind}/${m.tmdbId}/videos`, VID_LANGS).then(async (r) => {
      const box = $("#nvVids"); if (!box) return;
      const vids = vidList(r);
      if (!vids.some((v) => vidRank(v) <= 1)) { const vf = await ytTrailerVF(m); if (vf && !vids.some((v) => v.key === vf.key)) vids.unshift(vf); }
      if (!vids.length) return;
      const types = Object.keys(VTYPE).filter((t) => vids.some((v) => v.type === t));
      let cur = types[0];
      const draw = () => {
        const list = vids.filter((v) => v.type === cur);
        box.innerHTML = `<div class="nv-hrow"><h2 class="nv-h">${VTYPE[cur]}</h2>${types.length > 1 ? `<label class="nv-sel"><select id="vtype">${types.map((t) => `<option value="${t}" ${t === cur ? "selected" : ""}>${VTYPE[t]}</option>`).join("")}</select></label>` : ""}</div>
          <div class="nv-row">${list.map((v) => `<button class="nv-vid" data-k="${esc(v.key)}" data-n="${esc(v.name || "")}"><span class="th"><img src="${esc(ytThumb(v.key))}" alt="" loading="lazy" decoding="async"><span class="pl">${ICON.play}</span></span>
            <b>${esc(v.name || "Vidéo")}</b><small>${esc((v.published_at || "").slice(0, 4))}</small></button>`).join("")}</div>`;
        const sel = $("#vtype"); if (sel) sel.addEventListener("change", () => { cur = sel.value; draw(); });
        box.querySelectorAll("[data-k]").forEach((b) => b.addEventListener("click", () => playTrailerKey(b.dataset.k, b.dataset.n)));
      };
      box.hidden = false; draw();
    }).catch(() => {});

    // Saga puis « À voir aussi »
    if (m.collectionId && tmdbOn()) tget(`/collection/${m.collectionId}`).then(async (c) => {
      let parts = (c.parts || []).filter((p) => p.backdrop_path || p.poster_path);
      if (kidsNow()) { const ok = new Set((await filterKids(parts.map((p) => tpreview(p, "movie")))).map((x) => x.id)); parts = parts.filter((p) => ok.has("tmdb:movie:" + p.id)); }
      parts.sort((a, b) => String(a.release_date || "9999").localeCompare(String(b.release_date || "9999")));
      const box = $("#dtSaga"); if (!box || parts.length < 2) return;
      const nm = String(c.name || "").replace(/\s*-\s*Saga$/i, "").replace(/\s*Collection$/i, "").trim();
      box.innerHTML = `<section class="nv-sec"><h2 class="nv-h">${esc(nm)} - Saga</h2><div class="nv-row">${parts.map((p, i) => {
        const mv = tpreview(p, "movie"); if (!mv) return "";
        const cur = mv.id === m.id || String(p.id) === m.tmdbId;
        return `<button class="nv-saga${cur ? " cur" : ""}" data-open="movie|${esc(mv.id)}"><span class="img">${mv.background || mv.poster ? `<img src="${esc(mv.background || mv.poster)}" alt="" loading="lazy" decoding="async">` : ""}
          <span class="sg">SAGA · ${i + 1}/${parts.length}</span>${cur ? `<span class="now">Ce film</span>` : ""}<span class="ov"><b>${esc(mv.name)}</b><small>${[mv.releaseInfo, mv.imdbRating ? "★ " + mv.imdbRating : ""].filter(Boolean).map(esc).join(" · ")}</small></span></span></button>`;
      }).join("")}</div></section>`;
    }).catch(() => {});
    if (m.tmdbId && tmdbOn()) similarTitles(m.tmdbKind, m.tmdbId, !!(S.profile && S.profile.kids)).then(async (found) => {
      let list = found.map((o) => tpreview(o, series ? "series" : "movie")).filter((p) => p && p.poster && p.id !== m.id);
      if (kidsNow()) list = (await filterKids(list)).slice(0, 20);
      const box = $("#dtSim"); if (!box) return;
      if (list.length) box.innerHTML = `<section class="nv-sec"><h2 class="nv-h">${series ? "Séries à voir aussi" : "Films à voir aussi"}</h2><div class="nv-row nv-posters">${list.map(portraitHTML).join("")}</div></section>`;
    }).catch(() => {});

    // Actions
    $("#play").addEventListener("click", (e) => {
      if (e.currentTarget.classList.contains("soon")) { toast(e.currentTarget.dataset.msg || "Pas encore disponible dans tes sources. Reviens bientôt !", 3500); return; }
      go(`#/sources/${enc(m.type)}/${enc(m.id)}/${enc(vid)}`);
    });
    // « Prochainement » : sortie à venir, ou aucune source dans les add-ons (une source bloquée pour la langue compte comme présente)
    (() => {
      const pb = $("#play"); if (!pb) return;
      const rel = m.released ? new Date(m.released) : null;
      const future = rel && !isNaN(rel) && rel.getTime() > Date.now() + 864e5;
      const markSoon = (why) => {
        if (!document.body.contains(pb)) return;
        // Bouton compact sur une ligne : icône · « Prochainement » + date courte · compte à rebours (J-17)
        // Date courte pour tenir sur iPhone : « 16 déc » (année seulement si sortie à plus de 10 mois)
        const date = future ? rel.toLocaleDateString("fr-FR", rel.getTime() - Date.now() > 300 * 864e5 ? { day: "numeric", month: "short", year: "numeric" } : { day: "numeric", month: "short" }).replace(".", "") : "";
        const days = future ? Math.ceil((rel.getTime() - Date.now()) / 864e5) : 0;
        const left = !future ? "" : days <= 1 ? "Demain" : days <= 60 ? `J-${days}` : "";
        pb.classList.add("soon");
        pb.innerHTML = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg>
          <span class="sn-t"><small>${future ? "Sortie" : "Indisponible"}</small><b>${future ? esc(date) : "Aucune source"}</b></span>${left ? `<em class="sn-d">${left}</em>` : ""}`;
        pb.dataset.msg = why;
        const h = $(".nv-hero"); if (future && h && !h.querySelector(".nv-soon")) h.insertAdjacentHTML("beforeend", `<span class="nv-soon">Prochainement${left ? `<small>${left === "Demain" ? "Demain" : "Dans " + days + " jours"}</small>` : date ? `<small>${esc(date)}</small>` : ""}</span>`);
      };
      if (future) { markSoon("Sortie prévue le " + rel.toLocaleDateString("fr-FR", { day: "numeric", month: "long", year: "numeric" }) + "."); return; }
      // Film : sa source ; série : la source de l'épisode proposé (les autres épisodes se choisissent dans la liste)
      const sid = m.type === "movie" ? m.id : vid;
      if (!sid) return;
      const st = streams(m.type, sid);
      if (!st.total) return;
      // Anticipation : l'épisode suivant est cherché en tâche de fond pendant qu'on lit la fiche
      if (m.type === "series" && Array.isArray(m.episodes)) { const i = m.episodes.findIndex((x) => x.id === sid); if (i >= 0 && m.episodes[i + 1]) prefetchStreams(m.type, m.episodes[i + 1].id); }
      st.done.then((list) => { if (!list.length) markSoon(m.type === "movie" ? "Pas encore disponible dans tes sources. Reviens bientôt !" : "Cet épisode n'a pas encore de source. Reviens bientôt, ou choisis-en un autre dans la liste."); }).catch(() => {});
    })();
    // Ma liste : réagit dès que le doigt touche le bouton (pas d'attente du « click »), et ignore un 2e appui trop rapproché
    // (sinon un double appui retire puis remet aussitôt le titre).
    let libT = 0;
    const paintL = () => { const on = inLib(m.id); ["#libTop", "#lib"].forEach((q) => { const b = $(q); if (!b) return; b.innerHTML = on ? ICON.check : I_PLUS; b.classList.toggle("in-list", on); b.setAttribute("aria-pressed", on); }); };
    const toggleL = (e) => { if (e) e.preventDefault(); const now = Date.now(); if (now - libT < 700) return; libT = now;
      toggleLib(m); paintL(); toast(inLib(m.id) ? "Ajouté à ta liste ✓" : removedText(m.id)); if (navigator.vibrate) navigator.vibrate(10); };
    paintL();
    ["#libTop", "#lib"].forEach((q) => { const b = $(q); if (!b) return; b.addEventListener("pointerup", toggleL); b.addEventListener("click", (e) => e.preventDefault()); });
    $("#seen").addEventListener("click", () => {
      const was = !!(prog && finished(prog));
      saveProgress({ videoId: vid, metaId: m.id, type: m.type, name: m.name, poster: m.poster, background: m.background,
        season: tv ? tv.season : null, episode: tv ? tv.episode : null, episodeTitle: tv ? tv.title : null,
        position: was ? 0 : 1, duration: 1, updatedAt: Date.now() });
      toast(was ? "Marqué non vu" : "Marqué comme vu ✓"); route();
    });
    $("#more").addEventListener("click", () => {
      actionSheet(m.name, [
        ...(m.tmdbId ? [{ label: "Bande-annonce", icon: I_PLAY, run: () => playTrailer(m) }] : []),
        ...(started ? [{ label: "Recommencer depuis le début", icon: I_RESTART, run: () => { setProg(vid, () => ({ position: 0 })); go(`#/sources/${enc(m.type)}/${enc(m.id)}/${enc(vid)}`); } }] : []),
        { label: "Partager", icon: I_SHARE, run: async () => {
          const text = `${m.name}${m.releaseInfo ? " (" + m.releaseInfo + ")" : ""} — à regarder sur TVO`;
          try { if (navigator.share) await navigator.share({ title: m.name, text }); else { await navigator.clipboard.writeText(text); toast("Copié"); } } catch { /* annulé */ } } },
      ], { image: m.background || m.poster, wide: true, sub: [year, series ? "Série" : "Film"].filter(Boolean).join(" · ") });
    });
    const d = $("#desc"), dm = $("#descMore");
    if (d && dm) {
      requestAnimationFrame(() => { if (d.scrollHeight <= d.clientHeight + 2) dm.remove(); });
      dm.addEventListener("click", () => { const open = d.classList.toggle("clamp"); dm.textContent = open ? "Afficher plus ▾" : "Afficher moins ▴"; });
    }
  }

  let SRC_QUEUE = null;
  /** Source suivante de la liste classée (si la lecture échoue ou ne démarre pas). */
  // iPhone : le lecteur intégré lit MP4 / HLS, mais pas les MKV / AVI, ni le son DTS / TrueHD
  // Lecteur MPV natif (iPhone) : lit MKV, HEVC, DTS, TrueHD… comme Nuvio
  /** Appli Android installée (pas le site). */
  const ANDROID_APP = () => !!(window.Capacitor && Capacitor.getPlatform && Capacitor.getPlatform() === "android");
  // Lecteur de l'iPhone (moteur MPV) ; sur l'appli Android, le même module existe avec le moteur ExoPlayer (même lecteur, mêmes options)
  const MPV = () => !!((isIOS || ANDROID_APP()) && window.Capacitor && Capacitor.isPluginAvailable && Capacitor.isPluginAvailable("TvoMpv") && Capacitor.Plugins.TvoMpv && LS.get("mpv", true));
  // Navigateur seul (lien web : Safari, Chrome, Firefox, Edge, Opera…) : jamais dans les applis mobile/TV (qui ont leur propre moteur)
  const WEB_ONLY = () => !(window.Capacitor && Capacitor.getPlatform && Capacitor.getPlatform() !== "web");
  const BROWSER = (() => { const u = navigator.userAgent; return isIOS ? "safari" : /Firefox\//.test(u) ? "firefox" : /Chrome\/|Chromium\/|OPR\/|Edg\//.test(u) ? "chromium" : /Safari\//.test(u) ? "safari" : "autre"; })();
  /** Formats que le navigateur ne sait pas lire (selon le navigateur) : on les range après les autres et on les signale. */
  const webBad = (s) => {
    if (!s || !WEB_ONLY() || isIOS) return false;
    const t = `${s.name || ""} ${s.title || ""} ${s.url || ""}`;
    if (/\.(avi|wmv|flv|ts|iso)(\?|$)|\bavi\b|\bdts\b|dts-hd|truehd|\batmos\b|\beac3\b|\bddp\b|dolby/i.test(t)) return true;
    // Navigateur : une seule piste audio lue, pas de choix de langue. MULTI = souvent anglais ou sans son, on le range après les VFF/VF AAC.
    if (/\bmulti\b/i.test(t) && !/\baac\b/i.test(t)) return true;
    if (/\.mkv(\?|$)|\bmkv\b|\bremux\b/i.test(t) && BROWSER !== "chromium") return true; // Firefox : MKV non lu, on privilégie MP4/HLS français AAC // Chrome, Edge, Opera lisent le MKV (H.264 + AAC) ; Firefox et Safari non
    if (/hevc|x265|h\.?265|hvc1/i.test(t)) { try { return !document.createElement("video").canPlayType('video/mp4; codecs="hvc1.1.6.L93.B0"'); } catch { return true; } }
    return false;
  };
  const iosBad = (s) => (isIOS && !MPV() && !!s && /\.(mkv|avi|wmv|flv)(\?|$)|\bmkv\b|\bremux\b|\bdts\b|dts-hd|truehd|\bavi\b/i.test(`${s.name || ""} ${s.title || ""} ${s.url || ""}`)) || webBad(s);
  /** [ctx] : reprise automatique en plein film — même langue seulement, jamais un lien déjà essayé, un autre serveur d'abord. */
  function relaySource(ctx) {
    const R = ctx.rec; if (!SRC_QUEUE || SRC_QUEUE.videoId !== ctx.videoId) return null;
    const host = (u) => { try { return new URL(u).host; } catch { return ""; } };
    R.tried = R.tried || []; if (!R.tried.includes(ctx.s.url)) R.tried.push(ctx.s.url);
    if (R.tried.length > 6) return null;
    const FR = ["VF", "MULTI", "VFQ"], lang = srcLang(ctx.s, ctx.videoId), down = R.tried.map(host);
    const left = SRC_QUEUE.list.filter((x) => x.url && !R.tried.includes(x.url) && (!x.needsHeaders || MPV() || EXO()) && !iosBad(x));
    const pick = (l) => l.find((x) => !down.includes(host(x.url))) || l[0];
    const is = (x) => srcLang(x, ctx.videoId);
    return pick(left.filter((x) => is(x) === lang)) || (FR.includes(lang) && pick(left.filter((x) => FR.includes(is(x))))) || null;
  }
  function nextSource(cur) {
    if (!SRC_QUEUE) return null; const l = SRC_QUEUE.list; const i = l.findIndex((x) => x === cur || (x.url && x.url === cur.url));
    const rest = l.slice(i + 1).filter((x) => x.url && (!x.needsHeaders || MPV()));
    return rest.find((x) => !iosBad(x)) || rest[0] || null;
  }
  // Langue réellement observée dans les pistes audio du lecteur (prioritaire sur le nom fourni par l'add-on).
  const audioVerifiedKey = (url) => String(url || "").split("?")[0].replace(/\/+$/, "");
  const audioMediaKey = (videoId, addon) => videoId && addon ? String(videoId) + "|" + String(addon).trim().toLowerCase() : "";
  function saveAudioVerification(url, tracks, context = window.TVO_AUDIO_CONTEXT || {}) {
    if (!url || !Array.isArray(tracks)) return;
    const audio = tracks.filter((t) => t && String(t.type || "").toLowerCase() === "audio");
    if (!audio.length) return;
    const norm = (v) => String(v || "").normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase().trim();
    const hasFrench = audio.some((t) => {
      const lang = norm(t.lang || t.language), label = norm([t.title, t.label, t.name].filter(Boolean).join(" "));
      return /^(fr|fre|fra)([-_]|$)/.test(lang) || /(^|[^a-z])(french|francais|vff|vfq|vfi|vf2)([^a-z]|$)/.test(label);
    });
    const result = { fr: hasFrench, at: Date.now(), v: 2 };
    const all = LS.get("audio_verified", {}); all[audioVerifiedKey(url)] = result; LS.set("audio_verified", all);
    const mediaKey = audioMediaKey(context.videoId, context.addonName);
    if (mediaKey) { const byMedia = LS.get("audio_verified_media", {}); byMedia[mediaKey] = result; LS.set("audio_verified_media", byMedia); }
  }
  /** Langue d'une source d'après son nom et sa description : VF (français seul), MULTI (plusieurs langues dont le français),
   *  VOSTFR (VO sous-titrée en français) ou "" (autre langue / inconnue). VOSTFR est testé avant VF (il contient « fr »). */
  function srcLang(s, currentVideoId) {
    const raw = `${s.name || ""} ${s.title || ""} ${s.description || ""} ${s.language || ""}`;
    const t = raw.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
    const mediaKey = audioMediaKey(currentVideoId, s.addonName);
    const verified = (mediaKey && LS.get("audio_verified_media", {})[mediaKey]) || (s.url && LS.get("audio_verified", {})[audioVerifiedKey(s.url)]);
    const frText = /\b(vff|vfq|vfi|vf2|vf|true[ ._-]?french|french|francais|francaise|francophone)\b|🇫🇷/.test(t) && !/vostfr|vost-fr|sub\s?french|subfrench|\bstfr\b|french subtitles?|subtitles? in french/.test(t);
    // Une vérification faite par une ancienne version (v absent) ou négative alors que le nom annonce du français ne doit pas écraser le nom.
    if (verified && verified.v === 2 && Date.now() - verified.at < 90 * 864e5 && (verified.fr || !frText)) {
      if (verified.fr) {
        // Le nom annonce du français seul (pas de MULTI ni d'anglais) : on affiche VF, pas MULTI.
        if (frText && !/\bmulti\b|multi-?audio|dual[ .-]?audio|🇬🇧|🇺🇸|\b(eng|english)\b/.test(t)) return /vfq|\bfr[-_]ca\b|quebec|quebecois|canad/.test(t) ? "VFQ" : "VF";
        return "MULTI";
      }
      if (/vostfr|vost-fr|sub\s?french|subfrench|\bstfr\b|french subtitles?|subtitles? in french|sous[- ]titres? francais/.test(t)) return "VOSTFR";
      return "VO";
    }
    // Les sous-titres français ne signifient pas une piste audio française : traiter ce cas avant VF.
    if (/vostfr|vost-fr|sub\s?french|subfrench|\bstfr\b|french subtitles?|subtitles? in french|sous[- ]titres? francais/.test(t)) return "VOSTFR";
    const fr = /\b(vff|vfq|vfi|vf2|vf|true[ ._-]?french|french|fre|fra|francais|francaise|francophone|fr)\b|\bfr[-_](fr|ca|be|ch)\b|🇫🇷|[\[(|]\s*fr\s*[\])|]/.test(t);
    if (/\bmulti\b|multi-?audio|dual[ .-]?audio/.test(t) || (fr && /🇬🇧|🇺🇸|\b(eng|english)\b/.test(t))) return "MULTI";
    if (fr && /vfq|\bfr[-_]ca\b|quebec|quebecois|canad/.test(t)) return "VFQ"; // français québécois
    if (fr) return "VF";
    // Film ou série d'origine française : sa version originale est en français.
    const baseId = String(currentVideoId || "").split(":")[0];
    if (baseId && (FR_ORIG.has(baseId) || FR_ORIG.has(String(currentVideoId).split(":").slice(0, 3).join(":")))) return "VF";
    return "";
  }
  /** Le lecteur du téléphone Android ne sait pas choisir la langue d'un fichier MULTI (il prend souvent l'anglais) :
   *  là, une source VF (français seul) passe avant une MULTI. Ailleurs, MULTI et VF sont équivalentes (français choisi tout seul). */
  const multiAudioOk = () => isIOS || !!(window.Capacitor && Capacitor.isNativePlatform && Capacitor.isNativePlatform() && Capacitor.getPlatform() !== "android") || !/Android/i.test(navigator.userAgent);
  const isFrL = (l) => l === "VF" || l === "MULTI" || l === "VFQ";
  /** Fichier 3D (deux images côte à côte ou l'une sur l'autre) : s'affiche en « 2 écrans » sur un lecteur normal, donc jamais choisi en premier. */
  const is3D = (s) => /(^|[^a-z0-9])(3d|h-?sbs|half[ ._-]?sbs|f-?sbs|sbs|h-?ou|half[ ._-]?ou|over[ ._-]?under|anaglyph)([^a-z0-9]|$)/i.test(`${s.name || ""} ${s.title || ""} ${s.description || ""}`);
  const langRank = (l) => l === "VF" ? 3 : l === "VFQ" ? 2 : l === "MULTI" ? (multiAudioOk() ? 3 : 2) : l === "VOSTFR" ? 1 : 0;
  const addonLogo = (name) => { const a = S.addons.find((x) => x.manifest && x.manifest.name === name); return a && a.manifest.logo ? a.manifest.logo : ""; };
  async function screenSources(type, metaId, videoId) {
    setTabs(null);
    app.innerHTML = header("Sources", `<button class="icon-btn" onclick="history.back()" aria-label="Retour">${ICON.back}</button>`)
      + `<div class="pad" id="info"></div><div class="pad small muted" id="status" style="margin:12px 0 6px"></div><div class="src-bar" id="srcBar" hidden><i></i></div><div class="list" id="list"></div>`;
    const m = await meta(type, metaId);
    if (kidsNow() && (!m || await kidsRefused(m, type))) { app.innerHTML = header("Sources", backBtn()) + KIDS_NO; return; }
    const v = m && m.videos.find((x) => x.id === videoId);
    // En-tête : image du titre en fond, affiche, nom, épisode
    $("#info").innerHTML = m ? `<div class="src-hero">${m.background || m.poster ? `<img class="sh-bg" src="${esc(m.background || m.poster)}" alt="" onerror="this.remove()">` : ""}
        ${m.poster ? `<img class="sh-po" src="${esc(m.poster)}" alt="" onerror="this.remove()">` : ""}
        <div class="sh-t"><b>${esc(m.name)}</b>${v && v.season != null ? `<span class="sh-ep">Saison ${v.season} · Épisode ${v.episode}</span>${v.title ? `<span class="sh-sub">${esc(v.title)}</span>` : ""}` : `<span class="sh-sub">${[m.releaseInfo, typeLabel(m.type, false)].filter(Boolean).map(esc).join(" · ")}</span>`}</div></div>` : "";
    // Mode « choisir la source à télécharger » (bouton Télécharger d'une fiche ou d'un épisode)
    const dlMode = !!DLP() && sessionStorage.getItem("tvo.dlmode") === videoId;
    if (!dlMode) sessionStorage.removeItem("tvo.dlmode");
    if (dlMode) $("#info").insertAdjacentHTML("afterend", `<div class="pad"><div class="dl-mode">${I_DL}<span><b>Choisis la source à télécharger</b><small>${dlOpts().wifi ? "En Wi-Fi uniquement" : "Wi-Fi, 4G ou 5G"} · le poids est indiqué sous la qualité (1080p ≈ 2 Go, 4K ≈ 15 Go)</small></span></div></div>`);
    const found = []; let done = 0;
    const pendingNames = new Set(); // add-ons qui n'ont pas encore répondu (affichés pendant la recherche)
    const test = new Map(); // url -> { ms, ok }
    const openQ = new Set(); let showOther = false; // par défaut : uniquement les sources en français (VF / VFQ)
    const lang = (s) => srcLang(s, videoId);
    const size = (s) => { const m = (s.name + " " + s.title).match(/(\d+(?:[.,]\d+)?)\s?(GB|Go|MB|Mo)\b/i); return m ? m[1].replace(",", ".") + " " + (/g/i.test(m[2]) ? "Go" : "Mo") : ""; };
    // Détail lisible : ligne du titre de l'add-on (nom du fichier, langue, codec…) + codec détecté
    const detail = (s) => {
      const t = `${s.name} ${s.title}`; const tags = [];
      if (/hevc|x265|h\.?265/i.test(t)) tags.push("HEVC"); else if (/x264|h\.?264|avc/i.test(t)) tags.push("H.264");
      if (/dolby vision|\bdv\b/i.test(t)) tags.push("Dolby Vision"); else if (/hdr/i.test(t)) tags.push("HDR");
      if (/atmos/i.test(t)) tags.push("Atmos"); else if (/5\.1/.test(t)) tags.push("5.1");
      if (/\bmkv\b/i.test(t)) tags.push("MKV"); else if (/\bmp4\b/i.test(t)) tags.push("MP4");
      const line = String(s.title || "").replace(/[\u{1F300}-\u{1FAFF}\u{2600}-\u{27BF}]/gu, " ").split("\n").map((x) => x.trim()).filter(Boolean)
        .filter((x) => x.toLowerCase() !== String(s.name).trim().toLowerCase())[0] || "";
      return [line.slice(0, 90), tags.join(" · ")].filter(Boolean).join("  |  ");
    };
    const score = (s) => { const r = test.get(s.url); const alive = !r ? 1 : r.ok ? 2 : 0;
      return alive * 1e8 - (is3D(s) ? 1.5e8 : 0) + (iosBad(s) ? -2e8 : 3e7) /* WebTVO: audio français obligatoire, sources incertaines en dernier */ + langRank(lang(s)) * 1e6 + s.quality * 1e5 - (r && r.ok ? Math.min(r.ms, 99999) : 50000); };
    // Test rapide : on mesure le temps de réponse de chaque lien (sans télécharger la vidéo)
    const queue = []; let running = 0;
    const pump = () => {
      while (running < 6 && queue.length) {
        const s = queue.shift(); running++;
        const t0 = performance.now(); const ctl = new AbortController(); const to = setTimeout(() => ctl.abort(), 6000);
        fetch(s.url, { method: "HEAD", signal: ctl.signal, headers: s.headers || {} })
          .then((r) => test.set(s.url, { ok: r.ok || r.status === 405 || r.status === 206, ms: Math.round(performance.now() - t0) }))
          .catch(() => test.set(s.url, { ok: false, ms: 99999 }))
          .finally(() => { clearTimeout(to); running--; schedule(); pump(); });
      }
    };
    let raf = 0; const schedule = () => { if (raf) return; raf = setTimeout(() => { raf = 0; if (document.body.contains($("#list") || document.body)) draw(st.total); }, 400); };
    const badge = (s) => { if (!s.url) return `<span class="sp ext">Lien externe</span>`;
      if (iosBad(s)) return `<span class="sp bad">${isIOS ? "Avec VLC" : "À vérifier"}</span>`;
      const r = test.get(s.url); if (!r) return `<span class="sp wait">Test…</span>`;
      if (!r.ok) return `<span class="sp bad">Hors ligne</span>`;
      return `<span class="sp ${r.ms < 500 ? "fast" : r.ms < 1500 ? "mid" : "slow"}">${r.ms < 500 ? "Très rapide" : r.ms < 1500 ? "Rapide" : "Lente"}</span>`; };
    // Carte d'une source : pastille de qualité à gauche, nom du fichier, langue (couleur), poids, codec, vitesse, bouton lecture
    const fileLine = (s) => String(s.title || "").replace(/[\u{1F300}-\u{1FAFF}\u{2600}-\u{27BF}]/gu, " ").split("\n").map((x) => x.trim()).filter(Boolean)
      .filter((x) => x.toLowerCase() !== String(s.name).trim().toLowerCase())[0] || String(s.name || "").replace(/\n/g, " ");
    const release = srcRelease, techs = srcTechs;
    // Une source : qualité à gauche, contenu au milieu, poids et rapidité à droite. Toute la ligne se touche, sans bouton rond.
    const row = (s, isBest) => { const best = isBest === true, q = s.quality || 0, l = lang(s), rel = release(s), sz = size(s).replace(".", ",");
      const file = fileLine(s).replace(/\.(mkv|mp4|avi|m4v|ts|webm)$/i, "").replace(/(?<=\w)[._](?=\w)/g, " ").slice(0, 110), tech = [...techs(s), ...(best ? [s.addonName] : [])].filter(Boolean);
      return `<button class="card source src3 ${best ? "is-best" : ""} ${dlMode && !dlOk(s) ? "no-dl" : ""}" data-k="${esc(s._k)}">
        <span class="s3-q${q === 4 ? " uhd" : ""}"><b>${q ? qLabel(q) : "Auto"}</b><small>${["Qualité", "Basique", "HD", "Full HD", "Ultra HD"][q]}</small></span>
        <span class="s3-main"><span class="s3-top">${l ? `<span class="s3-l l-${l.toLowerCase()}">${l}</span>` : ""}<b>${esc(rel || file)}</b></span>
          ${tech.length ? `<span class="s3-tech">${tech.map(esc).join(" · ")}</span>` : ""}${rel && file ? `<span class="s3-file">${esc(file)}</span>` : ""}</span>
        <span class="s3-end">${sz ? `<b>${sz}</b>` : ""}${badge(s)}</span></button>`; };
    const pendTxt = () => pendingNames.size ? ` · en cours : ${[...pendingNames].slice(0, 3).join(", ")}${pendingNames.size > 3 ? "…" : ""}` : "";
    const draw = (total) => {
      const usable = found.filter((s) => (s.url || s.externalUrl) && !isBad(s));
      const qOk = usable.filter(qpass), qFallback = qpref() !== "all" && !qOk.length && usable.length > 0;
      const allPlay = (qFallback ? usable : qOk).sort((a, b) => score(b) - score(a));
      const isFr = (s) => { const l = lang(s); return isFrL(l); };
      const hidden = allPlay.filter((s) => !isFr(s));
      const playable = showOther ? allPlay : allPlay.filter(isFr);
      const torrents = found.length - allPlay.length;
      const otherBtn = hidden.length ? `<button class="btn src-other" id="srcOther">${showOther ? "Masquer les autres langues" : `Afficher les autres langues (${hidden.length}) · VOSTFR, VO`}</button>` : "";
      const bindOther = () => { const ob = $("#srcOther"); if (ob) ob.addEventListener("click", () => { showOther = !showOther; draw(total); }); };
      const tested = playable.filter((s) => s.url && test.has(s.url)).length, toTest = playable.filter((s) => s.url).length;
      const searching = total > 0 && done < total;
      const bar = $("#srcBar"); if (bar) { bar.hidden = !searching; bar.firstElementChild.style.width = (total ? Math.round(100 * done / total) : 0) + "%"; }
      $("#status").classList.toggle("searching", searching);
      $("#status").textContent = total === 0 ? "Aucun add-on de sources installé."
        : searching ? `Recherche des sources… (${done}/${total} add-ons)` + (playable.length ? " · d'autres sources peuvent encore arriver" : hidden.length ? " · pas encore de version française" : "") + pendTxt()
        : tested < toTest ? `${playable.length} sources · test des liens ${tested}/${toTest}…`
        : `${playable.length} sources testées et classées` + (qpref() !== "all" ? ` · filtre ${QPREFS.find((x) => x[0] === qpref())[1]}${qFallback ? " (aucune source, toutes affichées)" : ""}` : "") + (torrents ? ` · ${torrents} torrent(s) non pris en charge` : "");
      if (!playable.length && hidden.length && done >= total) {
        $("#status").textContent = "Aucune source en français pour le moment";
        $("#list").innerHTML = `<div class="src-soon"><span class="ss-ic"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg></span>
          <h3>Pas encore en français</h3><p>Il n'y a pas encore de version VF ou VFQ. ${hidden.length} source${hidden.length > 1 ? "s" : ""} en VOSTFR ou VO ${hidden.length > 1 ? "existent" : "existe"}.</p>${otherBtn}</div>`;
        bindOther(); return;
      }
      if (!playable.length) {
        if (done < total) { $("#list").innerHTML = `<div class="src-wait"><i class="src-spin" aria-hidden="true"></i><span>${hidden.length ? "Pas encore de version française · la recherche continue…" : "Recherche dans tes add-ons…"}${pendingNames.size ? `<br><small class="muted">En cours : ${[...pendingNames].map(esc).join(", ")}</small>` : ""}</span></div>`; return; }
        const ep = v && v.season != null;
        // Aucune source du tout : message clair « Prochainement » (au lieu d'une page vide ou d'une fausse source)
        $("#status").textContent = total === 0 ? "Aucun add-on de sources installé." : (found.length ? "Aucune source lisible pour le moment" : "Aucune source pour le moment");
        $("#list").innerHTML = total === 0 ? `<div class="empty">Ajoute un add-on qui fournit des vidéos dans Réglages › Add-ons.</div>`
          : `<div class="src-soon"><span class="ss-ic"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg></span>
            <h3>Aucune source pour l'instant</h3><p>${uhdSeen.has(type + "|" + videoId) ? "Il n'existe qu'en 4K pour le moment, et TVO ne lit pas la 4K. La version 1080p arrive souvent ensuite" : (ep ? "Cet épisode n'a pas encore de source." : "Ce titre n'a pas encore de source.") + " Elles arrivent souvent après la sortie"} : reviens un peu plus tard.${ep ? " Les autres épisodes peuvent déjà être disponibles." : ""}</p>
            <button class="btn primary" id="srcRetry">Réessayer</button></div>`;
        const rb = $("#srcRetry"); if (rb) rb.addEventListener("click", () => { [...srcCache.keys()].forEach((k) => { if (k.endsWith("|" + type + "|" + videoId)) srcCache.delete(k); }); screenSources(type, metaId, videoId); });
        return;
      }
      const best = playable.find((s) => !s.url || (test.get(s.url) || {}).ok !== false) || playable[0];
      // Classement : Version française (VF + MULTI) › VOSTFR › Autres langues ; dans chaque partie, rangé par add-on (avec son logo)
      const LSEC = [["fr", "Version française", "VF, VFQ et MULTI", (l) => isFrL(l)], ["vost", "VOSTFR", "VO sous-titrée en français", (l) => l === "VOSTFR"], ["vo", "Autres langues", "Version originale ou langue non précisée", (l) => !l]];
      const addonHead = (n, cnt) => { const lg = addonLogo(n); return `<div class="src-addon"><span class="sa-ic">${esc((n || "?").slice(0, 2).toUpperCase())}${lg ? `<img src="${esc(lg)}" alt="" onerror="this.remove()">` : ""}</span><b>${esc(n)}</b><small>${cnt} lien${cnt > 1 ? "s" : ""}</small></div>`; };
      $("#list").innerHTML = `<div class="best-src"><div class="src-h"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3 7l4.5 4L12 4l4.5 7L21 7l-2 11H5L3 7zm2 13h14v2H5z"/></svg>Meilleure source<small>choisie pour lancer vite, en français</small></div>${row(best, true)}</div>` +
        LSEC.map(([key, title, sub, f]) => { const l = playable.filter((x) => f(lang(x))); if (!l.length) return "";
          const byAddon = []; l.forEach((x) => { let g = byAddon.find((y) => y[0] === x.addonName); if (!g) byAddon.push(g = [x.addonName, []]); g[1].push(x); });
          const open = openQ.has(key) || (key === "fr" && !openQ.has("fr-closed")) || (key !== "fr" && !playable.some((x) => isFrL(lang(x))) && key === "vost");
          return `<details class="qgroup lgroup" data-q="${key}" ${open ? "open" : ""}><summary><b>${title}</b><span class="small muted">${l.length} lien${l.length > 1 ? "s" : ""} · ${sub}</span><i class="chev"></i></summary>
            ${byAddon.map(([n, xs]) => addonHead(n, xs.length) + `<div class="list">${xs.map(row).join("")}</div>`).join("")}</details>`; }).join("");
      if (otherBtn) { $("#list").insertAdjacentHTML("beforeend", `<div class="pad">${otherBtn}</div>`); bindOther(); }
      $("#list").querySelectorAll("details.qgroup").forEach((d) => d.addEventListener("toggle", () => { const q = d.dataset.q;
        if (q === "fr") { d.open ? openQ.delete("fr-closed") : openQ.add("fr-closed"); } else d.open ? openQ.add(q) : openQ.delete(q); }));
      $("#list").querySelectorAll("button.source[data-k]").forEach((b) => {
        const s = playable.find((x) => x._k === b.dataset.k); if (!s || !s.url) return;
        const f = document.createElement("span"); f.className = "srep"; f.setAttribute("role", "button"); f.setAttribute("aria-label", "Signaler cette source"); f.textContent = "⚑";
        f.addEventListener("click", (e) => { e.stopPropagation(); e.preventDefault();
          if (!confirm("Signaler cette source ? Elle ne s'affichera plus (sur tous tes appareils) jusqu'à sa mise à jour.")) return;
          reportSource(s); toast("Source signalée : elle est retirée de la liste."); draw(st.total); });
        b.appendChild(f);
      });
      // Téléchargement (téléphone) : icône sur chaque source qui peut être téléchargée
      const canDl = DLP() && m && (m.type === "movie" || m.type === "series");
      if (canDl) $("#list").querySelectorAll("button.source[data-k]").forEach((b) => {
        const s = playable.find((x) => x._k === b.dataset.k); if (!dlOk(s)) return;
        const f = document.createElement("span"); f.className = "sdl"; f.setAttribute("role", "button"); f.setAttribute("aria-label", "Télécharger cette source"); f.innerHTML = I_DL;
        f.addEventListener("click", (e) => { e.stopPropagation(); e.preventDefault(); dlStart(m, v, s, videoId); });
        b.appendChild(f);
      });
      SRC_QUEUE = { list: playable, m, videoId };
      $("#list").querySelectorAll("[data-k]").forEach((b) => b.addEventListener("click", () => { const s = playable.find((x) => x._k === b.dataset.k); if (!s) return;
        if (dlMode) { if (!dlOk(s)) return toast("Cette source ne peut pas être téléchargée. Choisis-en une autre."); sessionStorage.removeItem("tvo.dlmode"); dlStart(m, v, s, videoId); history.back(); return; }
        playStream(m, s, videoId); }));
    };
    let k = 0;
    const st = streams(type, videoId, (items, a) => {
      if (a) pendingNames.delete(a.manifest.name);
      // Les liens « à résoudre » (débrideurs, /resolve/, /playback/) ne sont pas testés : un test lancerait leur préparation pour rien
      items.forEach((s) => { s._k = String(k++); found.push(s); if (s.url && /^https?:/.test(s.url) && !/resolve|playback|debrid|\/dl\/|\/stream\/[a-z]+\/[a-z0-9]{20,}/i.test(s.url) && !test.has(s.url)) queue.push(s); });
      done++; schedule(); pump();
    });
    (st.list || []).forEach((a) => pendingNames.add(a.manifest.name));
    draw(st.total);
  }

  // ------------------------------------------------------------------ téléchargements hors connexion (téléphone uniquement, comme Netflix)
  // Règles reprises de Netflix : 100 téléchargements maximum par appareil ; un téléchargement reste 30 jours,
  // et 48 h après la première lecture ; avertissement quand il reste moins de 7 jours ; Wi-Fi uniquement par défaut ;
  // « Téléchargements intelligents » pour les séries : l'épisode vu est supprimé et le suivant est téléchargé.
  const DLP = () => !!(window.Capacitor && Capacitor.isNativePlatform && Capacitor.isNativePlatform() && /^(ios|android)$/.test(Capacitor.getPlatform())
    && Capacitor.isPluginAvailable && Capacitor.isPluginAvailable("TvoDownload")) && Capacitor.Plugins.TvoDownload;
  const DL_MAX = 100, DL_KEEP = 30 * 864e5, DL_AFTER_PLAY = 48 * 36e5, DL_WARN = 7 * 864e5;
  const dlAll = () => LS.get("dl", []);
  // kind « progress » : seule l'avancée change (pas de nouveau rendu de la page) ; « change » : un téléchargement commence, finit ou disparaît
  const dlSave = (l, kind = "change") => { LS.set("dl", l); if (kind === "change") DL_STORE = null; window.dispatchEvent(new CustomEvent("tvo-dl", { detail: kind })); };
  const dlMine = () => dlAll().filter((d) => !S.profile || !d.profile || d.profile === S.profile.id);
  const dlGet = (videoId) => dlMine().find((d) => d.videoId === videoId);
  const dlUpd = (videoId, f) => { const l = dlAll(); const d = l.find((x) => x.videoId === videoId && (!S.profile || !x.profile || x.profile === S.profile.id)); if (d) { f(d); dlSave(l); } return d; };
  // Par défaut : 4G / 5G autorisées (comme demandé), qualité « Standard » pour économiser l'espace
  const dlOpts = () => ({ wifi: false, smart: true, quality: "std", ...LS.get("dlopts", {}) });
  const dlSrc = (p) => (p ? (Capacitor.convertFileSrc ? Capacitor.convertFileSrc(p) : "file://" + p) : "");
  const dlExpiry = (d) => { if (d.state !== "done") return 0; let e = (d.doneAt || Date.now()) + DL_KEEP; if (d.firstPlay) e = Math.min(e, d.firstPlay + DL_AFTER_PLAY); return e; };
  const dlLeftLabel = (d) => { const left = dlExpiry(d) - Date.now(); if (!left || left > DL_WARN) return "";
    return left < 36e5 ? "Expire dans moins d'1 h" : left < 864e5 ? `Expire dans ${Math.floor(left / 36e5)} h` : `Expire dans ${Math.ceil(left / 864e5)} j`; };
  const fmtBytes = (b) => !(b > 0) ? "" : b >= 1e9 ? (b / 1e9).toFixed(1).replace(".", ",") + " Go" : Math.max(1, Math.round(b / 1e6)) + " Mo";
  /** Source téléchargeable : un vrai fichier vidéo en http(s) (pas un flux découpé HLS/DASH, pas un torrent, pas une chaîne en direct). */
  const dlOk = (s) => !!(s && s.url && /^https?:/i.test(s.url) && !/\.m3u8(\?|$)|\.mpd(\?|$)|\/manifest|\/hls\//i.test(s.url));
  /** Poids annoncé par la source (en octets), 0 si inconnu. */
  const dlSizeOf = (s) => { const m = (`${s.name || ""} ${s.title || ""}`).match(/(\d+(?:[.,]\d+)?)\s?(GB|Go|MB|Mo)\b/i); return m ? parseFloat(m[1].replace(",", ".")) * (/g/i.test(m[2]) ? 1e9 : 1e6) : 0; };
  const dlActive = () => dlMine().filter((d) => d.state !== "expired" && d.state !== "failed");
  const dlFile = (videoId) => String(videoId).replace(/[^\w.-]/g, "_");
  let dlTimer = null;

  async function dlStart(m, v, s, videoId, quiet) {
    const P = DLP(); if (!P) return toast("Les téléchargements se font dans l'appli TVO sur téléphone.");
    if (!dlOk(s)) return toast("Cette source ne peut pas être téléchargée. Choisis-en une autre.");
    const cur = dlGet(videoId);
    if (cur && (cur.state === "done" || cur.state === "running" || cur.state === "waiting")) return quiet || toast(cur.state === "done" ? "Déjà téléchargé ✓" : "Téléchargement déjà en cours");
    if (dlAll().filter((d) => d.state !== "expired" && d.state !== "failed").length >= DL_MAX)
      return quiet || alert(`Tu as atteint la limite de ${DL_MAX} téléchargements sur cet appareil. Supprime des téléchargements pour en ajouter d'autres.`);
    if (cur) await dlDelete(cur, true);
    // Place libre : on prévient avant de remplir le téléphone
    const need = dlSizeOf(s) || 2.5e9;
    try { const st = await P.storage(); if (st && st.free > 0 && st.free < need + 1.5e9 && !quiet
      && !confirm(`Il ne reste que ${fmtBytes(st.free)} sur le téléphone et ce fichier fait ${dlSizeOf(s) ? fmtBytes(need) : "environ 2 à 3 Go"}. Télécharger quand même ?`)) return; } catch { /* */ }
    const ext = ((s.url.split("?")[0].match(/\.(mkv|mp4|m4v|mov|avi|webm|ts)$/i) || [])[1] || "mp4").toLowerCase();
    const base = dlFile(videoId);
    const title = m.type === "series" && v ? `${m.name} · S${v.season} É${v.episode}` : m.name;
    let r;
    try { r = await P.start({ url: s.url, headers: s.headers || {}, file: `${base}.${ext}`, title, wifiOnly: dlOpts().wifi }); }
    catch (e) { return toast("Téléchargement impossible : " + (e.message || e), 4000); }
    const sz = (`${s.name} ${s.title}`.match(/(\d+(?:[.,]\d+)?)\s?(GB|Go|MB|Mo)\b/i) || []);
    const d = { videoId, metaId: m.id, type: m.type, name: m.name, poster: m.poster || "", background: m.background || "",
      season: v && v.season != null ? v.season : null, episode: v && v.episode != null ? v.episode : null, epTitle: v ? v.title || "" : "",
      nid: r.nid, path: r.path, state: "waiting", bytes: 0, total: 0, addedAt: Date.now(), profile: S.profile ? S.profile.id : null,
      src: { addon: s.addonName || "", quality: s.quality || 0, lang: srcLang(s) || "", size: sz[1] ? sz[1].replace(",", ".") + " " + (/g/i.test(sz[2]) ? "Go" : "Mo") : "" } };
    dlSave([d, ...dlAll().filter((x) => !(x.videoId === videoId && x.profile === d.profile))]);
    // Affiche et image de fond gardées sur le téléphone, pour la page Téléchargements hors connexion
    [["poster", "_p"], ["background", "_b"]].forEach(([k, sfx]) => { if (d[k] && /^https?:/.test(d[k])) P.fetchSmall({ url: d[k], file: base + sfx + ".jpg" })
      .then((x) => dlUpd(videoId, (y) => { y[k + "Path"] = x.path; })).catch(() => {}); });
    if (!quiet) toast(dlOpts().wifi ? "Téléchargement lancé (en Wi-Fi) · Ma liste › Téléchargements" : "Téléchargement lancé · Ma liste › Téléchargements", 3500);
    dlWatch();
  }
  async function dlDelete(d, silent) {
    const P = DLP();
    if (P) {
      if (d.state !== "done" && d.nid) await P.cancel({ nid: d.nid }).catch(() => {});
      for (const p of [d.path, d.posterPath, d.backgroundPath]) if (p) await P.remove({ path: p }).catch(() => {});
    }
    dlSave(dlAll().filter((x) => !(x.videoId === d.videoId && x.profile === d.profile)));
    if (!silent) toast("Téléchargement supprimé");
  }
  /** Suivi de l'avancement (toutes les 1,5 s tant qu'un téléchargement est en cours). */
  function dlWatch() {
    const P = DLP(); if (!P || dlTimer) return;
    const tick = async () => {
      const run = dlAll().filter((d) => d.state === "waiting" || d.state === "running");
      if (!run.length) { clearInterval(dlTimer); dlTimer = null; return; }
      let r; try { r = await P.status({ ids: run.map((d) => d.nid) }); } catch { return; }
      const l = dlAll(); let ch = false, big = false;
      (r.items || []).forEach((it) => { const d = l.find((x) => x.nid === it.nid); if (!d) return;
        const st = it.state === "done" ? "done" : it.state === "failed" ? "failed" : it.state === "running" ? "running" : "waiting";
        if (d.state !== st) big = true;
        if (d.state !== st || d.bytes !== it.bytes) { ch = true; d.state = st; d.bytes = it.bytes || 0; if (it.total > 0) d.total = it.total;
          if (st === "done") { d.doneAt = Date.now(); d.total = d.total || d.bytes; toast(`« ${d.name}${d.episode != null ? ` S${d.season} É${d.episode}` : ""} » est téléchargé ✓`); } } });
      if (ch) dlSave(l, big ? "change" : "progress");
    };
    dlTimer = setInterval(tick, 1500); tick();
  }
  /** Téléchargements expirés (30 jours, ou 48 h après la première lecture) : le fichier est supprimé, le titre reste avec « Télécharger à nouveau ». */
  async function dlPurge() {
    const P = DLP(); if (!P) return;
    const l = dlAll(); let ch = false;
    for (const d of l) if (d.state === "done" && dlExpiry(d) < Date.now()) { if (d.path) await P.remove({ path: d.path }).catch(() => {}); d.state = "expired"; d.path = null; ch = true; }
    if (ch) dlSave(l);
  }
  /** Lecture hors connexion du fichier téléchargé. */
  async function dlPlay(d) {
    const P = DLP(); if (!P || !d || d.state !== "done" || !d.path) return toast("Ce téléchargement n'est pas disponible.");
    const ex = await P.exists({ path: d.path }).catch(() => ({ exists: true }));
    if (!ex.exists) { dlUpd(d.videoId, (x) => { x.state = "failed"; x.path = null; }); return toast("Le fichier a disparu du téléphone. Télécharge-le à nouveau.", 4000); }
    if (!d.firstPlay) dlUpd(d.videoId, (x) => { x.firstPlay = Date.now(); });
    const eps = dlMine().filter((x) => x.metaId === d.metaId && x.season != null).sort((a, b) => a.season - b.season || a.episode - b.episode)
      .map((x) => ({ id: x.videoId, season: x.season, episode: x.episode, title: x.epTitle }));
    const v = d.season != null ? { id: d.videoId, season: d.season, episode: d.episode, title: d.epTitle } : null;
    const m = { id: d.metaId, type: d.type, name: d.name, poster: d.posterPath ? dlSrc(d.posterPath) : d.poster, background: d.backgroundPath ? dlSrc(d.backgroundPath) : d.background,
      videos: v ? eps : [{ id: d.videoId }], episodes: eps };
    const native = MPV() || EXO();
    const url = native ? (isIOS ? d.path : "file://" + d.path) : dlSrc(d.path);
    const p = S.prog.find((x) => x.videoId === d.videoId);
    openPlayer({ m, v, videoId: d.videoId, offline: true, subs: [], start: p && !finished(p) && fraction(p) > 0.02 ? p.position / 1000 : 0,
      s: { url, headers: {}, subtitles: [], name: "Téléchargé", title: d.name, addonName: d.src ? d.src.addon : "", quality: d.src ? d.src.quality : 0 } });
  }
  /** Téléchargements intelligents : épisode vu → supprimé, et l'épisode suivant est téléchargé (même add-on et même langue si possible). */
  async function dlSmart() {
    if (!DLP() || !dlOpts().smart || !S.profile || dlSmart.busy) return;
    dlSmart.busy = true;
    try { await dlSmartRun(); } finally { dlSmart.busy = false; }
  }
  async function dlSmartRun() {
    for (const d of dlMine().filter((x) => x.type === "series" && x.state === "done")) {
      const p = S.prog.find((x) => x.videoId === d.videoId); if (!p || !atCredits(p)) continue;
      await dlDelete(d, true);
      toast(`Épisode vu supprimé des téléchargements (S${d.season} É${d.episode})`);
      try {
        const m = await meta(d.type, d.metaId); if (!m || !m.episodes) continue;
        const eps = m.episodes.filter((e) => e.season > 0).sort((a, b) => a.season - b.season || a.episode - b.episode);
        const i = eps.findIndex((e) => e.id === d.videoId), next = eps[i + 1];
        if (!next || dlGet(next.id)) continue;
        const all = (await Promise.race([streams(m.type, next.id).done, sleep(30000).then(() => [])])).filter((s) => dlOk(s) && !isBad(s));
        const want = d.src || {};
        // Qualité Standard : 1080p au plus et le fichier le plus léger ; Supérieure : la meilleure image
        const std = dlOpts().quality !== "high";
        const qs = (x) => std ? ((x.quality || 0) <= 3 ? 1 : 0) * 5 - Math.min(dlSizeOf(x) || 3e9, 2e10) / 4e9 : (x.quality || 0);
        const pick = all.sort((a, b) => (is3D(a) - is3D(b)) * 1000 + ((b.addonName === want.addon) - (a.addonName === want.addon)) * 100
          + ((srcLang(b) === want.lang) - (srcLang(a) === want.lang)) * 50 + (langRank(srcLang(b)) - langRank(srcLang(a))) * 10 + (qs(b) - qs(a)))[0];
        if (pick) { await dlStart(m, next, pick, next.id, true); toast(`Épisode suivant en téléchargement (S${next.season} É${next.episode})`, 3500); }
      } catch { /* hors connexion : on réessaiera plus tard */ }
    }
  }
  /** Bouton « Télécharger » (fiche d'un film ou épisode) : on passe par la page des sources pour choisir celle à télécharger. */
  function dlChoose(m, videoId) {
    const d = dlGet(videoId);
    if (d && d.state === "done") return dlPlay(d);
    if (d && (d.state === "running" || d.state === "waiting")) { if (confirm("Annuler ce téléchargement ?")) dlDelete(d); return; }
    sessionStorage.setItem("tvo.dlmode", videoId);
    go(`#/sources/${enc(m.type)}/${enc(m.id)}/${enc(videoId)}`);
  }
  const I_DL = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 4v11M7 10l5 5 5-5"/><path d="M5 20h14"/></svg>';
  const I_DLOK = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M5 20h14"/><path d="M7 11l3.5 3.5L17 8"/></svg>';
  /** Petit indicateur d'état (icône, cercle de progression) pour un film ou un épisode. */
  function dlBadge(videoId) {
    const d = dlGet(videoId);
    if (!d || d.state === "expired" || d.state === "failed") return `<span class="dlic" data-dl-ic="${esc(videoId)}">${I_DL}</span>`;
    if (d.state === "done") return `<span class="dlic ok" data-dl-ic="${esc(videoId)}">${I_DLOK}</span>`;
    const pc = d.total > 0 ? Math.round(d.bytes / d.total * 100) : 0;
    return `<span class="dlic run" data-dl-ic="${esc(videoId)}" style="--p:${pc}"><i></i></span>`;
  }
  /** Contenu du bouton « Télécharger » de la fiche d'un film. */
  function dlBtnInner(videoId) {
    const d = dlGet(videoId);
    if (d && d.state === "done") return `${I_DLOK}<span><b>Téléchargé</b><small>${[fmtBytes(d.total || d.bytes), dlLeftLabel(d)].filter(Boolean).join(" · ") || "Lire hors connexion"}</small></span>`;
    if (d && (d.state === "running" || d.state === "waiting")) { const pc = d.total > 0 ? Math.round(d.bytes / d.total * 100) : 0;
      return `<span class="dl-ring" style="--p:${pc}"><i></i></span><span><b>${d.state === "waiting" ? "En attente…" : `Téléchargement ${pc} %`}</b><small>Touche pour annuler</small></span>`; }
    return `${I_DL}<span><b>${d && d.state === "expired" ? "Télécharger à nouveau" : "Télécharger"}</b><small>${d && d.state === "expired" ? "Le téléchargement a expiré" : "Pour regarder sans connexion"}</small></span>`;
  }
  const dlPct = (d) => d.total > 0 ? Math.round(d.bytes / d.total * 100) : 0;
  const dlProgText = (d) => `${d.total > 0 ? dlPct(d) + " % · " : ""}${fmtBytes(d.bytes) || "0 Mo"}${d.total > 0 ? " sur " + fmtBytes(d.total) : ""}`;
  /** Pendant un téléchargement : on met juste à jour la barre et le pourcentage (pas toute la page, ni l'espace du téléphone). */
  function dlPatch(box) {
    dlMine().forEach((d) => { const el = box.querySelector(`[data-dlid="${CSS.escape(d.videoId)}"]`); if (!el || d.state !== "running") return;
      const t = el.querySelector(".dl-pt"); if (t) t.textContent = dlProgText(d);
      const b = el.querySelector(".dl-bar i"); if (b) b.style.width = Math.max(3, dlPct(d)) + "%";
      const r = el.querySelector(".dl-ring"); if (r) r.style.setProperty("--p", dlPct(d)); });
  }
  let DL_STORE = null;
  /** Page « Téléchargements » (onglet de Ma liste). */
  function dlView(box) {
    const P = DLP(); if (!box) return;
    const o = dlOpts();
    const l = kidsNow() ? dlMine().filter((d) => kidsKnown({ type: d.type, id: d.metaId }) === true) : dlMine();
    const groups = []; l.forEach((d) => { let g = groups.find((x) => x.metaId === d.metaId); if (!g) groups.push(g = { metaId: d.metaId, type: d.type, name: d.name, items: [] }); g.items.push(d); });
    groups.forEach((g) => g.items.sort((a, b) => (a.season ?? 0) - (b.season ?? 0) || (a.episode ?? 0) - (b.episode ?? 0)));
    const img = (d) => d.posterPath ? dlSrc(d.posterPath) : d.poster;
    const stateLine = (d) => d.state === "done" ? [fmtBytes(d.total || d.bytes), d.src && d.src.quality ? qLabel(d.src.quality) : "", d.src && d.src.lang].filter(Boolean).join(" · ") + (dlLeftLabel(d) ? `</small><small><em class="dl-warn">${dlLeftLabel(d)}</em>` : "")
      : d.state === "expired" ? `<em class="dl-warn">Expiré</em>`
      : d.state === "failed" ? `<em class="dl-err">Échec du téléchargement</em>`
      : d.state === "waiting" ? (o.wifi ? "En attente du Wi-Fi…" : "En attente…")
      : `<span class="dl-pt">${dlProgText(d)}</span>`;
    const action = (d) => d.state === "done" ? `<button class="dl-act play" data-dlplay="${esc(d.videoId)}" aria-label="Lire">${ICON.play}</button>`
      : d.state === "expired" || d.state === "failed" ? `<button class="dl-act again" data-dlagain="${esc(d.videoId)}" aria-label="Télécharger à nouveau">${I_DL}</button>`
      : `<span class="dl-ring" style="--p:${d.total > 0 ? Math.round(d.bytes / d.total * 100) : 0}"><i></i></span>`;
    const item = (d, ep) => `<div class="dl-item ${d.state}" data-dlid="${esc(d.videoId)}"><button class="dl-main" ${d.state === "done" ? `data-dlplay="${esc(d.videoId)}"` : `data-open="${esc(d.type)}|${esc(d.metaId)}"`}>
        <span class="dl-th ${ep ? "dlw" : ""}">${(ep ? (d.backgroundPath ? dlSrc(d.backgroundPath) : d.background) : img(d)) ? `<img src="${esc(ep ? (d.backgroundPath ? dlSrc(d.backgroundPath) : d.background) : img(d))}" alt="" onerror="this.remove()">` : ""}</span>
        <span class="dl-tx"><b>${ep ? `${d.episode}. ${esc(d.epTitle || "Épisode " + d.episode)}` : esc(d.name)}</b>${ep ? `<small>Saison ${d.season}</small>` : ""}<small>${stateLine(d)}</small>
          ${d.state === "running" ? `<span class="dl-bar"><i style="width:${d.total > 0 ? Math.round(d.bytes / d.total * 100) : 3}%"></i></span>` : ""}</span></button>
        ${action(d)}<button class="dl-del" data-dldel="${esc(d.videoId)}" aria-label="Supprimer">${ICON.trash || "✕"}</button></div>`;
    box.innerHTML = `
      <div class="dl-store" id="dlStore"><div class="dl-st1"><b>Stockage</b><span id="dlStoreT"></span></div>
        <div class="dl-sbar"><i class="u"></i><i class="o"></i></div>
        <div class="dl-leg"><span><i class="u"></i>TVO <b id="dlU">–</b></span><span><i class="o"></i>Autres <b id="dlO">–</b></span><span><i class="f"></i>Libre <b id="dlF">–</b></span></div></div>
      ${l.length ? groups.map((g) => g.type === "series"
        ? `<section class="dl-grp"><div class="dl-gh"><span class="dl-gpo">${img(g.items[0]) ? `<img src="${esc(img(g.items[0]))}" alt="" onerror="this.remove()">` : ""}</span><div><b>${esc(g.name)}</b><small>${g.items.length} épisode${g.items.length > 1 ? "s" : ""} · ${fmtBytes(g.items.reduce((a, d) => a + (d.state === "done" ? d.total || d.bytes : 0), 0)) || "en cours"}</small></div></div>${g.items.map((d) => item(d, true)).join("")}</section>`
        : `<section class="dl-grp">${g.items.map((d) => item(d, false)).join("")}</section>`).join("")
        : `<div class="empty lempty"><span class="lempty-ic">${I_DL}</span><h2>Aucun téléchargement</h2><p>Touche « Télécharger » sur la fiche d'un film, ou l'icône ${I_DL.replace("<svg", '<svg class="inl"')} à côté d'un épisode ou d'une source.</p><a class="btn primary" href="#/home">Trouver des titres</a></div>`}
      <div class="list dl-opts">
        <div class="card dl-q"><b>Qualité de téléchargement</b><small>Pour les téléchargements automatiques des séries</small>
          <div class="lseg dl-qseg"><button class="${o.quality !== "high" ? "on" : ""}" data-dlq="std">Standard · plus léger</button><button class="${o.quality === "high" ? "on" : ""}" data-dlq="high">Supérieure</button></div></div>
        <label class="card sw"><span><b>Wi-Fi uniquement</b><small>${o.wifi ? "Les données mobiles ne sont pas utilisées" : "Télécharge aussi en 4G / 5G (attention à ton forfait)"}</small></span><input type="checkbox" id="dlWifi" ${o.wifi ? "checked" : ""}><i></i></label>
        <label class="card sw"><span><b>Téléchargements intelligents</b><small>Séries : l'épisode vu est supprimé et le suivant est téléchargé automatiquement</small></span><input type="checkbox" id="dlSmartT" ${o.smart ? "checked" : ""}><i></i></label>
        <div class="card small muted dl-rules"><b>Bon à savoir</b><span>• Disponible 30 jours, puis 48 h après la première lecture</span><span>• ${DL_MAX} téléchargements maximum sur ce téléphone</span><span>• Un film en Standard ≈ 1 à 3 Go, en Supérieure ≈ 5 Go ou plus : choisis une source légère pour garder de la place</span><span>• Gardé dans TVO, pas dans tes photos</span></div>
      </div>`;
    box.querySelectorAll("[data-dlplay]").forEach((b) => b.addEventListener("click", (e) => { e.stopPropagation(); dlPlay(dlGet(b.dataset.dlplay)); }));
    box.querySelectorAll("[data-dldel]").forEach((b) => b.addEventListener("click", (e) => { e.stopPropagation(); const d = dlGet(b.dataset.dldel); if (!d) return;
      if (!confirm(d.state === "done" || d.state === "expired" || d.state === "failed" ? `Supprimer « ${d.name}${d.episode != null ? ` S${d.season} É${d.episode}` : ""} » du téléphone ?` : "Annuler ce téléchargement ?")) return; dlDelete(d); }));
    box.querySelectorAll("[data-dlagain]").forEach((b) => b.addEventListener("click", (e) => { e.stopPropagation(); const d = dlGet(b.dataset.dlagain); if (!d) return;
      dlChoose({ type: d.type, id: d.metaId }, d.videoId); }));
    const wf = $("#dlWifi"); if (wf) wf.addEventListener("change", () => { LS.set("dlopts", { ...dlOpts(), wifi: wf.checked }); dlView(box); });
    box.querySelectorAll("[data-dlq]").forEach((b) => b.addEventListener("click", () => { LS.set("dlopts", { ...dlOpts(), quality: b.dataset.dlq }); dlView(box); }));
    const sm = $("#dlSmartT"); if (sm) sm.addEventListener("change", () => LS.set("dlopts", { ...dlOpts(), smart: sm.checked }));
    const showStore = (s) => { const t = $("#dlStoreT"), bar = $("#dlStore"); if (!t || !s || !s.total) return;
      const used = s.used || 0, other = Math.max(0, s.total - s.free - used);
      bar.querySelector(".dl-sbar .u").style.width = Math.max(used ? 1.5 : 0, used / s.total * 100) + "%"; bar.querySelector(".dl-sbar .o").style.width = other / s.total * 100 + "%";
      $("#dlU").textContent = fmtBytes(used) || "0 Mo"; $("#dlO").textContent = fmtBytes(other); $("#dlF").textContent = fmtBytes(s.free);
      // Estimation simple : film ≈ 2 Go en Standard (1080p léger), ≈ 5 Go en Supérieure ; épisode ≈ 0,8 Go
      const per = o.quality === "high" ? 5e9 : 2e9, room = Math.max(0, s.free - 2e9);
      t.innerHTML = s.free < 4e9 ? `<em class="dl-warn">Presque plein</em>`
        : `≈ ${Math.floor(room / per)} films ou ${Math.floor(room / (o.quality === "high" ? 2e9 : 8e8))} épisodes`; };
    // L'espace est relu seulement quand un téléchargement se termine, commence ou est supprimé (pas pendant)
    if (DL_STORE) showStore(DL_STORE);
    if (P && (!DL_STORE || dlView.fresh)) P.storage().then((x) => { DL_STORE = x; showStore(x); }).catch(() => {});
    dlView.fresh = false;
  }

  // ------------------------------------------------------------------ icône de l'appli (iPhone) : choisie dans les réglages, sans réinstaller
  const APP_ICONS = [[null, "Classique", "#0c1634", "#3d7cff"], ["IconTurquoise", "Turquoise", "linear-gradient(135deg,#2fd6cf,#2a5be8)", "#fff"],
    ["IconNuit", "Nuit", "#050505", "#3d7cff"], ["IconClair", "Clair", "linear-gradient(#fff,#e6edff)", "#3d7cff"],
    ["IconNoel", "Noël", "linear-gradient(135deg,#c8102e,#6b0a1a)", "#fff"], ["IconOr", "Or", "#121214", "#e0b04a"]];
  const APPICON = () => window.Capacitor && Capacitor.getPlatform && Capacitor.getPlatform() === "ios" && Capacitor.Plugins && Capacitor.Plugins.AppIcon;
  const ICON_FILE = { "": "classique", IconTurquoise: "turquoise", IconNuit: "nuit", IconClair: "clair", IconNoel: "noel", IconOr: "or" };
  const iconTile = ([n, label]) => `<button class="aicon" data-icon="${n || ""}"><span class="aiprev">${BIMG(`icons/${ICON_FILE[n || ""]}.png`)}</span><span>${label}</span></button>`;
  /** Réglages en sections repliables (ouvertes/fermées mémorisées). */
  // ---------- AllDebrid : connexion par code PIN, jours Premium restants (clé gardée sur cet appareil uniquement)
  const AD = "https://api.alldebrid.com";
  async function adUser(k) {
    const r = await fetch(`${AD}/v4/user`, { headers: { Authorization: "Bearer " + k } });
    const j = await r.json();
    if (j.status !== "success") { const e = new Error((j.error && j.error.message) || "Erreur AllDebrid"); e.code = j.error && j.error.code; throw e; }
    return j.data.user;
  }
  function drawAD() {
    const box = $("#adCard"); if (!box) return;
    const k = LS.get("ad_key", null);
    const head = (sub) => `<div class="ad-row"><span class="ad-ic">AD<img src="https://www.google.com/s2/favicons?domain=alldebrid.com&amp;sz=128" alt="" onerror="this.remove()"></span><div class="ad-tx"><b>AllDebrid</b><small>${sub}</small></div></div>`;
    if (!k) {
      box.innerHTML = head("Connecte ton compte pour voir tes jours Premium restants") + `<button class="btn primary block" id="adGo">Connecter AllDebrid</button>`;
      $("#adGo").addEventListener("click", adConnect); return;
    }
    box.innerHTML = head("Chargement…");
    adUser(k).then((u) => {
      if (!document.body.contains(box)) return;
      const until = (u.premiumUntil || 0) * 1000;
      const days = until ? Math.max(0, Math.ceil((until - Date.now()) / 86400000)) : 0;
      const lvl = !u.isPremium || days <= 3 ? "bad" : days <= 15 ? "warn" : "ok";
      box.innerHTML = head(esc(u.username || "Compte connecté")) + `
        <div class="ad-days ${lvl}">${u.isPremium ? `<b>${days}</b><span>jour${days > 1 ? "s" : ""} Premium restant${days > 1 ? "s" : ""}</span>` : `<b>—</b><span>Pas d'abonnement Premium actif</span>`}</div>
        ${u.isPremium && until ? `<p class="small muted" style="margin:0">Jusqu'au ${new Date(until).toLocaleDateString("fr-FR", { day: "numeric", month: "long", year: "numeric" })}</p>` : ""}
        <div class="two-btn"><a class="btn" href="https://alldebrid.com/offer/" target="_blank" rel="noopener">Prolonger</a><button class="btn danger" id="adOut">Déconnecter</button></div>`;
      $("#adOut").addEventListener("click", () => { if (!confirm("Déconnecter AllDebrid de cet appareil ?")) return; LS.set("ad_key", null); drawAD(); });
    }).catch((e) => {
      if (!document.body.contains(box)) return;
      if (/AUTH/.test(e.code || "")) { LS.set("ad_key", null); toast("Connexion AllDebrid expirée, reconnecte-toi", 4000); drawAD(); return; }
      box.innerHTML = head("Impossible de joindre AllDebrid pour le moment") + `<button class="btn block" id="adRetry">Réessayer</button>`;
      $("#adRetry").addEventListener("click", drawAD);
    });
  }
  /** À l'ouverture : AllDebrid expire aujourd'hui/demain ou a expiré → bannière (une fois par jour). */
  async function adExpiryAlert() {
    const k = LS.get("ad_key", null); if (!k) return;
    const today = new Date().toISOString().slice(0, 10);
    if (LS.get("ad_warn_day", "") === today) return;
    let u; try { u = await adUser(k); } catch { return; }
    const until = (u.premiumUntil || 0) * 1000;
    const days = until ? Math.ceil((until - Date.now()) / 86400000) : 0;
    if (u.isPremium && days > 1) return;
    LS.set("ad_warn_day", today);
    const expired = !u.isPremium || days <= 0;
    notice({ id: "adBanner", tone: expired ? "danger" : "warn",
      title: expired ? "Ton abonnement AllDebrid a expiré" : "AllDebrid expire demain",
      sub: expired ? "Les sources débridées ne se lancent plus. Prolonge-le pour continuer." : `Fin le ${new Date(until).toLocaleDateString("fr-FR", { day: "numeric", month: "long" })} : pense à le prolonger.`,
      actions: [{ label: "Prolonger", primary: true, run: (b, btn, close) => { window.open("https://alldebrid.com/offer/", "_blank"); close(); } }, { label: "Plus tard", run: (b, btn, close) => close() }] });
  }
  async function adConnect() {
    const box = $("#adCard"); if (!box) return;
    let d;
    try { const j = await (await fetch(`${AD}/v4.1/pin/get`)).json(); d = j.data; if (!d || !d.pin) throw 0; }
    catch { toast("AllDebrid ne répond pas, réessaie", 4000); return; }
    box.innerHTML = `<div class="ad-row"><span class="ad-ic">AD<img src="https://www.google.com/s2/favicons?domain=alldebrid.com&amp;sz=128" alt="" onerror="this.remove()"></span><div class="ad-tx"><b>Connexion à AllDebrid</b><small>Saisis ce code sur alldebrid.com/pin</small></div></div>
      <div class="ad-pin">${esc(d.pin)}</div>
      <a class="btn primary block" href="${esc(d.user_url)}" target="_blank" rel="noopener">Ouvrir AllDebrid et valider</a>
      <p class="small muted" style="margin:0;text-align:center" id="adWait">En attente de ta validation…</p>
      <button class="btn block" id="adCancel">Annuler</button>`;
    let stop = false;
    $("#adCancel").addEventListener("click", () => { stop = true; drawAD(); });
    const end = Date.now() + (d.expires_in || 600) * 1000;
    while (!stop && Date.now() < end && document.body.contains(box)) {
      await new Promise((r) => setTimeout(r, 5000));
      if (stop || !document.body.contains(box)) return;
      try {
        const body = new URLSearchParams({ pin: d.pin, check: d.check });
        const j = await (await fetch(`${AD}/v4/pin/check`, { method: "POST", body })).json();
        if (j.status === "success" && j.data && j.data.activated && j.data.apikey) { LS.set("ad_key", j.data.apikey); toast("AllDebrid connecté ✓"); drawAD(); return; }
        if (j.status === "error") break;
      } catch { /* réseau : on réessaie */ }
    }
    if (!stop && document.body.contains(box)) { toast("Code expiré, recommence", 4000); drawAD(); }
  }
  const SECT_INFO = { "Compte": "Ton compte TVO et la synchronisation", "Gestion des profils": "Activer, désactiver et modifier les profils", "Inviter ma famille": "QR code ou code à 6 chiffres pour rejoindre ton compte", "Clés API": "TMDB et clé de synchronisation (masquées)", "Icône de l'appli": "Classique, turquoise, nuit, clair, Noël, or", "Installer sur la télé": "Code Downloader 8626101 et étapes", "Connecter une TV": "QR code ou code à 6 chiffres", "Lecteur": "Lecteur intégré ou appli externe",
    "Titres et résumés (TMDB)": "Catalogues et fiches en français", "Sous-titres": "Taille, couleur, fond, contour", "Add-ons": "Sources, catalogues, chaînes, sous-titres, accès par profil", "Rangées des pages": "Films et séries : ajouter, retirer, ordre", "Apparence": "Clair ou sombre, style et ambiance", "Application": "Version et mises à jour" };
  const SECT_GROUPS = [
    ["Mon compte", ["Compte", "Inviter ma famille"]],
    ["Télévision", ["Installer sur la télé", "Connecter une TV"]],
    ["Lecture et contenus", ["Lecteur", "Sous-titres", "Add-ons", "Rangées des pages", "Titres et résumés (TMDB)"]],
    ["Apparence", ["Apparence"]],
    ["Administration", ["@accounts", "Gestion des profils", "Clés API"]],
    ["Application", ["Application"]],
  ];
  const SECT_ICON = { "Compte": ["check", "#3d7cff"], "Inviter ma famille": ["smile", "#22c55e"], "Connecter une TV": ["live", "#0ea5e9"], "Installer sur la télé": ["series", "#0d9488"], "Lecteur": ["play", "#22c55e"], "Sous-titres": ["doc", "#06b6d4"], "Add-ons": ["plus", "#8b5cf6"],
    "Rangées des pages": ["home", "#f59e0b"], "Titres et résumés (TMDB)": ["doc", "#14b8a6"], "Apparence": ["bolt", "#ec4899"], "Icône de l'appli": ["grid", "#6366f1"],
    "Gestion des profils": ["smile", "#f97316"], "Clés API": ["more", "#64748b"], "Application": ["settings", "#475569"] };
  function makeCollapsible(root, openByDefault) {
    const st = LS.get("setopen", {});
    root.querySelectorAll("h2.section-title.section").forEach((h) => {
      const title = h.textContent.trim();
      const d = document.createElement("details"); d.className = "sect";
      d.open = title in st ? st[title] : openByDefault.includes(title);
      d.dataset.title = title; const ic = SECT_ICON[title] || ["settings", "#64748b"];
      d.innerHTML = `<summary class="sect-head"><span class="sect-ic" style="--ic:${ic[1]}">${ICON[ic[0]] || ""}</span><span class="sect-t"><b>${esc(title)}</b>${SECT_INFO[title] ? `<small>${esc(SECT_INFO[title])}</small>` : ""}</span><i class="chev"></i></summary><div class="sect-body"></div>`;
      const body = d.lastElementChild; let n = h.nextElementSibling;
      h.replaceWith(d);
      while (n && !n.matches("h2.section-title.section")) { const nx = n.nextElementSibling; body.appendChild(n); n = nx; }
      d.addEventListener("toggle", () => { st[title] = d.open; LS.set("setopen", st); });
    });
    // Blocs groupés par thème (style réglages iPhone), dans un ordre logique
    const all = [...root.querySelectorAll("details.sect")];
    if (!all.length) return;
    const anchor = document.createElement("div"); all[0].before(anchor);
    const groups = SECT_GROUPS.map(([label, titles]) => {
      const items = titles.map((t) => all.find((d) => d.dataset.title === t) || (t === "@accounts" && root.querySelector("#goAcc"))).filter(Boolean);
      if (!items.length) return null;
      const wrap = document.createElement("section"); wrap.className = "sect-block";
      wrap.innerHTML = `<h3 class="sect-label">${esc(label)}</h3><div class="sect-group"></div>`;
      items.forEach((d) => wrap.lastElementChild.appendChild(d)); return wrap;
    }).filter(Boolean);
    const left = all.filter((d) => !d.closest(".sect-block"));
    if (left.length) { const w = document.createElement("section"); w.className = "sect-block"; w.innerHTML = `<div class="sect-group"></div>`; left.forEach((d) => w.firstElementChild.appendChild(d)); groups.push(w); }
    anchor.replaceWith(...groups);
  }
  let openAd = null; // add-on déplié dans les réglages
  /** Choix unique : une option par ligne, avec son explication. Le texte passe à la ligne, il n'est jamais coupé. */
  const optList = (title, attr, opts, cur) => `<div class="opt-l">${title}</div><div class="opts" role="radiogroup" aria-label="${title}">${opts.map(([v, l, d]) =>
    `<button class="opt ${cur === v ? "on" : ""}" role="radio" aria-checked="${cur === v}" data-${attr}="${v}"><i></i><span><b>${l}</b>${d ? `<small>${d}</small>` : ""}</span></button>`).join("")}</div>`;
  function screenSettings() {
    setTabs(null);
    const p = S.profile;
    const draw = () => {
      app.innerHTML = header("Réglages", `<button class="icon-btn" onclick="history.back()" aria-label="Retour">${ICON.back}</button>`) + `
      <div class="set-hero">
        ${avatar(p)}
        <div class="set-who"><b>${esc(p.name)}</b>
          <span><span class="pstat ${profileStatus(p)[1]}">${esc(profileStatus(p)[0])}</span></span>
          ${acct() ? `<small>Profil du compte « ${esc(acct().user)} »${isAccountAdmin() ? (isAdmin(p) ? " · gère tous les comptes TVO" : " · compte administrateur") : ""}</small>` : ""}</div>
        <div class="set-acts"><button class="btn" id="editP">${ICON.edit} Modifier</button><button class="btn" id="switchP">${ICON.series} Changer</button></div>
      </div>
      ${(() => { const L = S.prog || [], mv = L.filter((x) => x.type === "movie" && finished(x)).length, ep = L.filter((x) => x.type !== "movie" && finished(x)).length,
        h = L.reduce((n, x) => n + Math.max(0, Math.min(x.position || 0, x.duration || x.position || 0)), 0) / 3600000;
        return L.length ? `<div class="set-stats"><span><b>${mv}</b>film${mv > 1 ? "s" : ""} vu${mv > 1 ? "s" : ""}</span><span><b>${ep}</b>épisode${ep > 1 ? "s" : ""} vu${ep > 1 ? "s" : ""}</span><span><b>${h < 1 ? Math.round(h * 60) + " min" : (h < 10 ? h.toFixed(1).replace(".", ",") : Math.round(h)) + " h"}</b>regardé</span></div>` : ""; })()}
      ${acctOk() && isAdmin(p) ? `<h2 class="section-title section"><span>Inviter ma famille</span></h2>
      <div class="list">
        <div class="card small muted">Pour qu'un proche se connecte à ton compte sans ton identifiant ni ton mot de passe : sur l'écran de connexion de TVO, il touche « Scanner le QR » ou « Taper le code ». Il choisit ensuite son profil.</div>
        <button class="btn primary block" id="famGo">Afficher un code famille</button><div id="famBox"></div>
      </div>` : ""}
      <h2 class="section-title section"><span>Compte</span></h2>
      <div class="list">
        ${acct() ? `<div class="card" style="display:flex;align-items:center;gap:12px"><div style="flex:1;min-width:0"><b>${esc(acct().user)}</b><div><span class="pstat ${acct().role === "admin" ? "admin" : "std"}">${acct().role === "admin" ? "Administrateur" : "Compte actif"}</span>${acct().expires_at && acct().role !== "admin" ? ` <span class="small muted">jusqu'au ${new Date(acct().expires_at).toLocaleDateString("fr-FR", { day: "numeric", month: "long" })}</span>` : ""}</div></div></div>
${isAdmin(p) ? `          <details class="card"><summary class="small">Mon adresse e-mail</summary><div class="list"><div class="small muted">Pour être prévenu quand ton accès est activé ou prolongé.</div>
            <input class="field" id="myMail" type="email" inputmode="email" autocapitalize="off" placeholder="ton@email.fr"><button class="btn primary block" id="myMailGo">Enregistrer</button></div></details>
          ${acct().role !== "admin" ? `<details class="card"><summary class="small">Supprimer mon compte</summary><div class="list"><div class="small muted">Efface définitivement ton compte, tes profils, ta liste et ta progression.</div>
            <input class="field" id="dPass" type="password" autocomplete="current-password" placeholder="Ton mot de passe"><button class="btn danger block" id="dGo">Supprimer définitivement</button></div></details>` : ""}
          <details class="card"><summary class="small">Changer le mot de passe</summary><div class="list">
            <input class="field" id="pOld" type="password" autocomplete="current-password" placeholder="Mot de passe actuel">
            <input class="field" id="pNew" type="password" autocomplete="new-password" placeholder="Nouveau mot de passe">
            <div class="pmeter" id="pNewM"><i></i></div>
            <input class="field" id="pNew2" type="password" autocomplete="new-password" placeholder="Confirme le nouveau mot de passe">
            <label class="small muted showpw"><input type="checkbox" id="pShow"> Afficher les mots de passe</label>
            <button class="btn primary block" id="pGo">Changer le mot de passe</button>
            <div class="small muted">Changer le mot de passe déconnecte aussi tes autres appareils.</div></div></details>
          <details class="card"><summary class="small">Déconnecter tous mes appareils</summary><div class="list">
            <div class="small muted">Si tu penses que quelqu'un utilise ton compte : tous les autres appareils sont déconnectés immédiatement.</div>
            <input class="field" id="rPass" type="password" autocomplete="current-password" placeholder="Ton mot de passe">
            <button class="btn danger block" id="rGo">Déconnecter les autres appareils</button></div></details>` : `<div class="card small muted">Mot de passe, e-mail et appareils du compte : réservés au profil principal (${esc((S.profiles.find((x) => isAdmin(x)) || {}).name || "principal")}).</div>`}`
        : `<div class="card small muted">Crée ton compte TVO pour retrouver Ma liste, Continuer à regarder, tes profils et tes add-ons sur tous tes appareils.</div>
          <div class="seg wide" id="acctSeg"><button class="on" data-m="in">Se connecter</button><button data-m="up">Créer un compte</button></div>
          <input class="field" id="aUser" autocapitalize="off" autocorrect="off" spellcheck="false" autocomplete="username" placeholder="Identifiant">
          <input class="field" id="aPass" type="password" autocomplete="current-password" placeholder="Mot de passe">
          <div class="pmeter" id="aPassM" hidden><i></i><span></span></div>
          <input class="field" id="aPass2" type="password" autocomplete="new-password" placeholder="Confirme le mot de passe" hidden>
          <label class="small muted showpw"><input type="checkbox" id="aShow"> Afficher le mot de passe</label>
          <button class="btn primary block" id="aGo">Se connecter</button>
          <div id="aMsg" class="small" style="color:#ff8a8a"></div>`}
        <div id="syncStatus" class="small" style="color:var(--cyan)">${esc(syncState.status)}</div>
      </div>
      <h2 class="section-title section"><span>Installer sur la télé</span></h2>
      <div class="list"><div class="card tv-install">
        <div class="tvi-code"><small>Code Downloader</small><b>8626101</b><button class="btn" id="dlCopy">Copier</button></div>
        <ol class="tvi-steps">
          <li>Sur la télé (Android TV, box, Fire TV), installe l'appli gratuite <b>Downloader</b> depuis le store.</li>
          <li>Dans les réglages de la télé, autorise Downloader à installer des applis («&nbsp;Sources inconnues&nbsp;»).</li>
          <li>Ouvre Downloader, tape le code <b>8626101</b> puis «&nbsp;Go&nbsp;»&nbsp;: TVO se télécharge et s'installe.</li>
          <li>Ouvre TVO sur la télé, puis connecte-la à ton compte avec «&nbsp;Connecter une TV&nbsp;» juste en dessous.</li>
        </ol>
        <div class="small muted">Adresse directe : aftv.news/8626101</div></div></div>
      <h2 class="section-title section"><span>Connecter une TV</span></h2>
      <div class="list">
        <div class="card small muted">Sur la télé : scanne le QR code avec l'appareil photo, ou saisis ici le code affiché sur la télé. Tu peux aussi afficher un code ici et le taper sur la télé avec la télécommande (« J'ai un code »).</div>
        <button class="btn block" id="tvShowCode">Afficher un code pour la télé</button><div id="tvCodeBox"></div>
        <div style="display:grid;grid-template-columns:1fr auto;gap:8px">
          <input class="field" id="tvCode" inputmode="numeric" maxlength="6" placeholder="Code TV (6 chiffres)" autocomplete="one-time-code">
          <button class="btn primary" id="tvGo">Connecter</button></div>
        <details class="card"><summary class="small">Relier sans compte (code entre appareils)</summary>
          <div class="list">
          <div class="two-btn"><button class="btn" id="syncNow">Synchroniser</button><button class="btn" id="syncCode">Afficher un code</button></div>
          <div id="codeBox"></div>
          <div style="display:grid;grid-template-columns:1fr auto;gap:8px">
            <input class="field" id="claim" inputmode="numeric" maxlength="6" placeholder="J'ai un code (6 chiffres)" autocomplete="one-time-code">
            <button class="btn primary" id="claimGo">Relier</button></div></div></details>
      </div>
      <h2 class="section-title section"><span>Lecteur</span></h2>
      ${optList("Lecteur vidéo", "pl", [["tvo", "Lecteur TVO", "Recommandé"], ["vlc", "VLC", "Ouvre l'appli VLC, si elle est installée"], ...(isIOS ? [["infuse", "Infuse", "Ouvre l'appli Infuse, si elle est installée"]] : [])], S.player)}
      ${isIOS && window.Capacitor && Capacitor.isPluginAvailable && Capacitor.isPluginAvailable("TvoMpv") ? optList("Moteur du lecteur TVO", "mpv", [[true, "MPV", "Lit presque tout : MKV, HEVC, DTS"], [false, "Apple", "MP4 et HLS seulement"]], LS.get("mpv", true)) : ""}
      ${optList("Qualité des films", "qp", QPREFS, qpref())}
      <p class="pad small muted">Si aucune source n'a cette qualité, toutes sont affichées. La 4K n'est pas proposée. Réglage partagé avec la télé.</p>
      <p class="pad small muted">${isIOS ? "Le moteur MPV lit presque tout (MKV, HEVC, DTS, TrueHD, sous-titres intégrés), comme Nuvio. Le moteur Apple ne lit que MP4 et HLS." : ANDROID_APP() && MPV() ? "Le lecteur TVO lit presque tout (MKV, HEVC, sons Dolby et DTS, sous-titres intégrés) et te laisse choisir la langue audio, comme sur l'iPhone." : "Le lecteur TVO lit MP4, HLS et la plupart des MKV. Pour un fichier au son illisible (DTS, TrueHD), choisis VLC ou Infuse s'ils sont installés."}</p>
      <h2 class="section-title section"><span>Sous-titres</span></h2>
      <div class="pad" id="subSet">
        ${(() => { const sp = LS.get("subpref", { size: 1, box: false }); const sh = sp.box || sp.edge === 2 ? "none" : sp.edge === 1 ? "-1px -1px 0 #000,1px -1px 0 #000,-1px 1px 0 #000,1px 1px 0 #000" : "0 1px 3px #000,0 0 6px rgba(0,0,0,.85)";
          return `<div class="subprev" id="subPrev"><span style="font-size:${Math.round(17 * (sp.size || 1))}px;color:${sp.color || "#fff"};background:${sp.box ? "rgba(0,0,0,.72)" : "transparent"};text-shadow:${sh}">Voici l'aspect de tes sous-titres</span></div>`; })()}
        ${(() => { const sp = LS.get("subpref", { size: 1, box: false }); const row = (t, k, opts, cur) => `<div class="small" style="margin:12px 0 6px;font-weight:700">${t}</div><div class="chips">${opts.map(([v, l]) => `<button class="chip ${String(cur) === String(v) ? "on" : ""}" data-sp="${k}" data-v="${v}">${l}</button>`).join("")}</div>`;
          return row("Taille", "size", [[0.8, "Petite"], [1, "Normale"], [1.25, "Grande"], [1.5, "Très grande"]], sp.size)
            + row("Couleur", "color", [["#ffffff", "Blanc"], ["#ffe000", "Jaune"], ["#00e5ff", "Cyan"], ["#7cff6b", "Vert"]], sp.color || "#ffffff")
            + row("Fond noir", "box", [[0, "Sans fond"], [1, "Avec fond"]], sp.box ? 1 : 0)
            + row("Contour", "edge", [[0, "Ombre"], [1, "Contour"], [2, "Aucun"]], sp.edge || 0); })()}
        <p class="small muted">Ces réglages s'appliquent à tous tes films et séries, aussi sur le lecteur. Les sous-titres viennent du fichier ou de tes add-ons de sous-titres.</p>
        ${(() => { const subs = S.addons.map((a, i) => [a, i]).filter(([a]) => (a.manifest.resources || []).some((r) => (r.name || r) === "subtitles"));
          if (!subs.length) return `<div class="small" style="margin:16px 0 6px;font-weight:700">Sources de sous-titres</div><p class="small muted">Aucun add-on de sous-titres. Ajoutes-en un dans Add-ons (OpenSubtitles est gratuit).</p>`;
          return `<div class="small" style="margin:16px 0 6px;font-weight:700">Sources de sous-titres</div>
            <p class="small muted" style="margin:0 0 8px">${subs.length > 1 ? "Le n° 1 est proposé en premier dans le lecteur. Monte celui que tu préfères." : "Une seule source pour l'instant."}</p>
            <div class="subprio">${subs.map(([a, i], k) => `<div class="sprow ${k === 0 ? "first" : ""}"><span class="spn">${k + 1}</span><span class="spt"><b>${esc(a.manifest.name)}</b><small>${k === 0 ? "Prioritaire" : "Ensuite"}</small></span>
              ${isAdmin(p) && k > 0 ? `<button class="ab" data-sp="${i}|${subs[k - 1][1]}" aria-label="Monter">${ICON.up}</button>` : ""}${isAdmin(p) && k < subs.length - 1 ? `<button class="ab dn" data-sp="${i}|${subs[k + 1][1]}" aria-label="Descendre">${ICON.up}</button>` : ""}</div>`).join("")}</div>`; })()}
      </div>
      ${isAccountAdmin() || !isAdmin(p) ? "" : `      <h2 class="section-title section"><span>Titres et résumés (TMDB)</span></h2>
      <div class="list">
        <div class="card small muted">${tmdbKey() ? `Clé TMDB active (…${esc(tmdbKey().slice(-4))}). Catalogues, fiches et épisodes en français.` : "Ajoute ta clé API TMDB (gratuite sur themoviedb.org › Paramètres › API) : catalogues, titres, résumés et affiches en français. Elle passe aussi sur la TV par la synchro."}</div>
        <input class="field" id="tmdb" autocapitalize="off" autocorrect="off" spellcheck="false" placeholder="Clé d'API ou jeton d'accès en lecture">
        <div class="two-btn"><button class="btn primary" id="tmdbSave">Enregistrer</button>${tmdbKey() ? '<button class="btn danger" id="tmdbDel">Retirer</button>' : '<a class="btn" href="https://www.themoviedb.org/settings/api" target="_blank" rel="noopener">Obtenir une clé</a>'}</div>
      </div>
`}
      <h2 class="section-title section"><span>Add-ons</span></h2>
      <p class="pad small muted ad-intro" style="margin-top:-4px">Compatible avec les add-ons Stremio / Nuvio existants : colle l'adresse de leur manifest.json. Le premier est prioritaire. Les sources torrent seules ne sont pas lisibles.</p>
      <div class="list">${S.addons.length ? (() => { const act = S.addons.filter((a) => !a.off).length; const cats = S.addons.reduce((n, a) => n + ((a.manifest.catalogs || []).length), 0); return `<p class="small muted ad-sum">${S.addons.length} add-on${S.addons.length > 1 ? "s" : ""} · ${act} actif${act > 1 ? "s" : ""} · ${cats} catalogue${cats > 1 ? "s" : ""}. Touche un add-on pour ses réglages.</p>`; })() : ""}
        ${isAdmin(p) ? `<button class="btn accent block ad-addbtn" id="addA">${ICON.plus} Ajouter un add-on</button>` : ""}
        ${["Streaming", "Sous-titres", "Chaînes TV", "Catalogues", "Autres"].map((cat) => [cat, S.addons.map((a, i) => [a, i]).filter(([a]) => addonCategory(a) === cat)]).filter(([, g]) => g.length).map(([cat, g]) => g.map(([a, i]) => {
        const kinds = a.manifest.resources.map((r) => ({ catalog: "catalogues", meta: "fiches", stream: "vidéos", subtitles: "sous-titres" }[r.name])).filter(Boolean);
        const nCat = (a.manifest.catalogs || []).length;
        const typeLbl = (a.manifest.types || []).map((t) => ({ movie: "Films", series: "Séries", tv: "Chaînes TV" }[t] || t)).join(" / ");
        const metaLine = [typeLbl, kinds.join(", "), (a.manifest.idPrefixes || []).length ? `${a.manifest.idPrefixes.length} règle${a.manifest.idPrefixes.length > 1 ? "s" : ""} d'ID` : ""].filter(Boolean).join(" • ");
        const ini = esc((a.manifest.name || "?").trim().charAt(0).toUpperCase() || "?");
        const hue = [...(a.manifest.name || "?")].reduce((h, ch) => (h * 31 + ch.charCodeAt(0)) % 360, 7);
        let host = ""; try { host = new URL(a.url).host; } catch {}
        const icUrl = a.manifest.logo || (host ? "https://www.google.com/s2/favicons?domain=" + encodeURIComponent(host) + "&sz=128" : "");
        const mono = `<span class=&quot;ad-ic mono&quot; style=&quot;--h:${hue}&quot;>${ini}</span>`;
        const offFor = S.profiles.filter((pp) => (pp.off || []).includes(a.manifest.id)).length;
        const state = a.off ? "Désactivé" : !isAdmin(p) || !offFor ? "Actif" : S.profiles.length === 1 ? "Désactivé pour ton profil" : `Actif pour ${S.profiles.length - offFor} profil${S.profiles.length - offFor > 1 ? "s" : ""} sur ${S.profiles.length}`;
        // Une ligne par add-on ; actions, profils et détails s'ouvrent au toucher (et restent ouverts après un changement)
        return `<details class="card addon adl${a.off ? " ad-off" : ""}" data-ad="${esc(a.manifest.id)}" ${openAd === a.manifest.id ? "open" : ""}><summary class="top">${icUrl ? `<span class="ad-ic logo"><img src="${esc(icUrl)}" alt="" loading="lazy" decoding="async" data-fb="${host ? esc("https://www.google.com/s2/favicons?domain=" + encodeURIComponent(host) + "&sz=128") : ""}" onerror="if(this.dataset.fb&&this.src!==this.dataset.fb){this.src=this.dataset.fb;this.dataset.fb=''}else{this.parentNode.outerHTML='${mono}'}"></span>` : `<span class="ad-ic mono" style="--h:${hue}">${ini}</span>`}
          <span class="ad-head"><b class="ad-name2">${esc(a.manifest.name)}</b><span class="ad-ver2">${state}${isAdmin(p) && isAccountAdmin() && shareUrls().includes(a.url) ? " · partagé" : ""}</span></span>
          ${isAdmin(p) ? `<label class="sw ad-sw" title="État général : activé ou désactivé pour tout le monde"><input type="checkbox" data-master="${i}" aria-label="État général de ${esc(a.manifest.name)}" ${a.off ? "" : "checked"}><i></i></label>` : ""}<i class="chev"></i></summary>
          <div class="ad-more">
          ${isAdmin(p) && S.profiles.length === 1 ? `<div class="ptog"><span class="small muted">Add-on</span><button class="chip pa ${((p.off || []).includes(a.manifest.id)) ? "" : "on"}" data-pa="${i}|${esc(p.id)}">${(p.off || []).includes(a.manifest.id) ? "Désactivé" : "Activé"}</button></div>` : ""}
          ${isAdmin(p) && S.profiles.length > 1 ? `<div class="ptog"><span class="small muted">Activé pour</span>${S.profiles.map((pp) => `<button class="chip ${((pp.off || []).includes(a.manifest.id)) ? "" : "on"}" data-pa="${i}|${esc(pp.id)}">${esc(pp.name)}</button>`).join("")}</div>` : ""}
          ${isAdmin(p) && isAccountAdmin() && /^https?:/.test(a.url) ? `<div class="ptog"><span class="small muted">Famille</span><button class="chip ${shareUrls().includes(a.url) ? "on" : ""}" data-share="${i}">${shareUrls().includes(a.url) ? "✓ Partagé avec les comptes autorisés" : "Non partagé"}</button></div>` : ""}
          ${!isAdmin(p) ? "" : `<div class="actions ad-acts">${i > 0 ? `<button class="ab" data-up="${i}" aria-label="Monter" title="Monter">${ICON.up}</button>` : ""}${i < S.addons.length - 1 ? `<button class="ab dn" data-up="${i + 1}" aria-label="Descendre" title="Descendre">${ICON.up}</button>` : ""}${/^https?:/.test(a.url) ? `<button class="ab rf" data-rf="${i}" aria-label="Actualiser" title="Actualiser"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M20 12a8 8 0 1 1-2.3-5.7"/><path d="M20 4v5h-5"/></svg></button>` : ""}${a.manifest.configurable && /^https?:/.test(a.url) ? `<a class="ab cfg" href="${esc(a.url)}/configure" target="_blank" rel="noopener" aria-label="Configurer" title="Configurer">${ICON.settings}</a>` : ""}<button class="ab rm" data-rm="${i}" aria-label="Retirer" title="Retirer">${ICON.trash}</button></div>`}
          <div class="ad-meta">${esc([a.manifest.version ? "Version " + String(a.manifest.version).replace(/^v/i, "") : "", nCat ? `${nCat} catalogue${nCat > 1 ? "s" : ""}` : "", metaLine].filter(Boolean).join(" • "))}</div>
          ${a.manifest.description ? `<div class="small muted ad-desc">${esc(a.manifest.description)}</div>` : ""}
          ${a.off && isAdmin(p) ? `<div class="small muted">Désactivé pour tout le monde : il n'est pas utilisé.</div>` : ""}
          </div></details>`;
      }).join("")).join("")}
        ${(SHARED.addons || []).length ? `<div class="ad-cat">Partagés par l'administrateur<span>${SHARED.addons.length}</span></div>${SHARED.addons.map((x) => `<div class="card addon shared-ad"><div class="top">${x.manifest.logo ? `<img src="${esc(x.manifest.logo)}" alt="" onerror="this.remove()">` : ""}<div style="min-width:0"><b>${esc(x.manifest.name)}</b> <span class="sh-tag">Partagé</span><div class="small muted">Ajouté par l'administrateur du compte TVO, toujours à jour.</div></div></div></div>`).join("")}` : ""}
        ${isAccountAdmin() && isAdmin(p) && S.addons.length ? `<div class="card small muted ad-note">« Famille » : les add-ons partagés sont donnés aux comptes à qui tu ouvres l'accès dans Gestion des comptes (téléphone et télé). Attention : si l'adresse d'un add-on contient ta clé AllDebrid, ces comptes utilisent ton abonnement.</div>` : ""}
        ${isAdmin(p) ? "" : `<div class="card small muted ad-note">Seul le profil principal peut ajouter, retirer ou activer des add-ons pour chaque profil.</div>`}</div>
      <h2 class="section-title section"><span>Rangées des pages</span></h2>
      <p class="pad small muted" style="margin-top:-4px">Choisis les rangées des pages Films et Séries, et leur ordre. Chaque catalogue d'add-on peut devenir une rangée : les ${ADDON_ROWS} premiers de chaque page sont affichés.</p>
      <div class="list" id="homeEd"></div>
      <h2 class="section-title section"><span>Apparence</span></h2>
      
      <label class="card sw intro-sw"><span><b>Son à l'ouverture</b><small>Petit générique sonore quand TVO s'ouvre (coupé si le téléphone est en silencieux)</small></span><input type="checkbox" id="introSnd" ${introOn() ? "checked" : ""}><i></i></label>
      <div class="ap-l">Style</div>
      <div class="theme-pick ap-pick" id="themePick">
        ${[["glass", "Liquid Glass", "Effet verre, transparences"], ["classic", "Classique", "Surfaces pleines, sobres"]].map(([k, l, d]) => `<button class="ap-t t-${k === "glass" ? "glass" : "classic"} ${theme() === k ? "on" : ""}" data-theme="${k}">
          <span class="ap-prev th-${k}"><i class="h1"></i><i class="h2"></i><span class="mk"><u></u><u></u><u></u></span><span class="bar"></span></span><em class="ck">✓</em><b>${l}</b><small>${d}</small></button>`).join("")}</div>
      <div class="ap-l">Ambiance <small>${document.documentElement.dataset.mode === "light" ? "thème clair" : "thème sombre"} · suit la couleur du profil</small></div>
      ${iconTint() ? `<p class="small muted mode-note">Les couleurs suivent l'icône de l'appli choisie plus bas. Pour utiliser une ambiance, reprends l'icône « Classique ».</p>` : ""}
      <div class="amb-pick ap-pick" id="ambPick">${AMBS.map(([k, l, d]) => (document.documentElement.dataset.mode === "light" ? [k, ...AMBS_LIGHT[k]] : [k, l, d])).map(([k, l, d]) => `<button class="ap-t amb-t amb-${k} ${amb() === k ? "on" : ""}" data-amb="${k}"><span class="ap-prev am-${k}"><i class="h1"></i><i class="h2"></i><i class="h3"></i><span class="mk"><u></u><u></u><u></u></span></span><em class="ck">✓</em><b>${l}</b><small>${d}</small></button>`).join("")}</div></div>
      ${isAccountAdmin() && isAdmin(p) ? `<button class="sect-head sect-link" id="goAcc"><span class="sect-ic" style="--ic:#3d7cff">${ICON.doc}</span><span class="sect-t"><b>Comptes et activité</b><small>Créer et gérer les comptes · voir ce que chaque profil regarde</small></span><i class="chev r"></i></button>` : ""}
      ${isAdmin(p) ? `<h2 class="section-title section"><span>Gestion des profils</span></h2>
      <div class="list" id="pman"></div>
      ` : ""}${isAccountAdmin() && isAdmin(p) ? `<h2 class="section-title section"><span>Clés API</span></h2>
      <div class="list">
        <div class="card small muted">Visibles par l'administrateur uniquement. Masquées par défaut.</div>
        <div class="card keyrow"><span class="ht"><b>TMDB</b><small>Titres, résumés, affiches en français</small></span></div>
        <div class="keybox"><input class="field selectable" id="kTmdb" type="password" autocomplete="off" spellcheck="false" value="${esc(tmdbKey() || "")}" placeholder="Aucune clé">
          <button class="icon-btn" data-eye="kTmdb" aria-label="Afficher">👁</button><button class="icon-btn" data-copy="kTmdb" aria-label="Copier">⧉</button></div>
        <div class="two-btn"><button class="btn primary" id="kSave">Enregistrer</button>${tmdbKey() ? '<button class="btn danger" id="kDel">Retirer</button>' : ""}</div>
        <div class="card keyrow"><span class="ht"><b>Fanart.tv</b><small>Logos de titre, affiches et fonds HD</small></span></div>
        <div class="keybox"><input class="field selectable" id="kFanart" type="password" autocomplete="off" spellcheck="false" value="${esc(fanartKey() || "")}" placeholder="Aucune clé">
          <button class="icon-btn" data-eye="kFanart" aria-label="Afficher">👁</button><button class="icon-btn" data-copy="kFanart" aria-label="Copier">⧉</button></div>
        <div class="two-btn"><button class="btn primary" id="kfSave">Enregistrer</button>${fanartKey() ? '<button class="btn danger" id="kfDel">Retirer</button>' : ""}</div>
        <div class="card keyrow"><span class="ht"><b>Clé de synchronisation</b><small>Identifie tes données sur le serveur. Ne la partage jamais.</small></span></div>
        <div class="keybox"><input class="field selectable" id="kSync" type="password" readonly value="${esc(syncId())}"><button class="icon-btn" data-eye="kSync" aria-label="Afficher">👁</button><button class="icon-btn" data-copy="kSync" aria-label="Copier">⧉</button></div>
      </div>` : ""}
      <h2 class="section-title section"><span>Application</span></h2>
      <div class="list"><div class="card">Version ${esc(VERSION.name)}${SHELL !== VERSION.code ? ` <span class="small muted">· appli installée 1.0.${SHELL}</span>` : ""}<div class="small muted">TVO n'héberge aucun contenu : les vidéos viennent des add-ons que tu ajoutes.</div></div>
        <button class="btn block" id="upd">Rechercher une mise à jour</button></div>
      ${acct() ? `<div class="set-out"><button class="btn danger block" id="acctOut">${ICON.back || ""} Se déconnecter</button><small>Tes profils et ta liste restent sur ton compte.</small></div>` : ""}
      <div class="legal-links pad"><a href="#/legal/help">Aide</a><a href="#/legal/terms">Conditions d'utilisation</a><a href="#/legal/privacy">Confidentialité</a><a href="#/legal/about">À propos</a></div>`;
      makeCollapsible(app, acct() ? [] : ["Compte"]);
      // « Gestion des comptes » toujours en tête du bloc Administration (il restait caché dans Apparence)
      { const ga = $("#goAcc"), adm = [...app.querySelectorAll(".sect-block")].find((b) => (b.querySelector(".sect-label") || {}).textContent === "Administration");
        if (ga && adm) adm.querySelector(".sect-group").prepend(ga);
        else if (ga) { const w = document.createElement("section"); w.className = "sect-block"; w.innerHTML = `<h3 class="sect-label">Administration</h3><div class="sect-group"></div>`;
          w.lastElementChild.appendChild(ga); const appB = [...app.querySelectorAll(".sect-block")].pop(); if (appB) appB.before(w); } }
      // Déconnexion et liens légaux toujours visibles tout en bas (hors des rubriques repliables)
      ["set-out", "legal-links"].forEach((c) => { const n = app.querySelector("." + c); if (n) app.appendChild(n); });
      $("#editP").addEventListener("click", () => go("#/profile/" + enc(p.id)));
      $("#modePick") && $("#modePick").addEventListener("click", (e) => { const b = e.target.closest("[data-mode]"); if (!b) return; setMode(b.dataset.mode);
        $("#modePick").querySelectorAll("[data-mode]").forEach((x) => { const on = x === b; x.classList.toggle("on", on); x.setAttribute("aria-checked", on); }); });
      $("#ambPick").addEventListener("click", (e) => { const b = e.target.closest("[data-amb]"); if (!b) return; setAmb(b.dataset.amb);
        $("#ambPick").querySelectorAll("[data-amb]").forEach((x) => x.classList.toggle("on", x === b)); });
      $("#themePick").addEventListener("click", (e) => { const b = e.target.closest("[data-theme]"); if (!b) return; setTheme(b.dataset.theme);
        $("#themePick").querySelectorAll("[data-theme]").forEach((x) => x.classList.toggle("on", x === b)); });
      const drawHome = () => {
        const h = homeLayout();
        const special = [["continue", "Continuer à regarder", "Reprends là où tu t'es arrêté"], ["library", "Ma liste", "Tes films et séries enregistrés"], ["top10", "Top 10 de la semaine", "Les films et séries les plus regardés"], ["genres", "Catégories", "Action, comédie, horreur…"], ["collections", "Sagas et collections", "Toy Story, Fast & Furious, Harry Potter…"], ["platforms", "Plateformes", "Netflix, Prime Video, Disney+, Canal+…"]];
        const idx = (k) => { const i = h.order.indexOf(k); return i < 0 ? 1e9 : i; };
        const all = buildRows(null).filter((r) => r.a.url !== TMDB.URL || !NOROW.includes(String(r.c.id))).sort((a, b) => idx(a.key) - idx(b.key)).map((r) => [r.key, r.title]);
        const shown = all.filter(([k]) => !h.hidden.includes(k)), off = all.filter(([k]) => h.hidden.includes(k));
        const rt = window.__rowsTab || "movie";
        const tOf = (k) => String(k).split("|")[1];
        const vis = shown.filter(([k]) => tOf(k) === rt), offT = off.filter(([k]) => tOf(k) === rt);
        const sw = (k, on) => `<label class="sw mini"><input type="checkbox" data-hv="${esc(k)}" ${on ? "checked" : ""}><i></i></label>`;
        $("#homeEd").innerHTML = `
          <div class="hsub">Rangées spéciales</div>
          ${special.map(([k, t, d]) => `<div class="card hrow"><span class="ht"><b>${esc(t)}</b><small>${esc(d)}</small></span>${sw(k, !h.hidden.includes(k))}</div>`).join("")}
          <div class="seg rows-seg" id="rowsSeg"><button class="${rt === "movie" ? "on" : ""}" data-rt="movie">Page Films</button><button class="${rt === "series" ? "on" : ""}" data-rt="series">Page Séries</button></div>
          <div class="hsub">Rangées affichées <span>${vis.length}</span></div>
          ${vis.map(([k, t], i) => `<div class="card hrow"><span class="hnum">${i + 1}</span><span class="ht"><b>${esc(t)}</b></span>
            <span class="hmv"><button class="icon-btn" data-mv="${esc(k)}|-1" aria-label="Monter" ${i === 0 ? "disabled" : ""}>${ICON.up}</button><button class="icon-btn dn" data-mv="${esc(k)}|1" aria-label="Descendre" ${i === vis.length - 1 ? "disabled" : ""}>${ICON.up}</button></span>${sw(k, true)}</div>`).join("") || `<div class="card small muted">Aucune rangée affichée sur cette page.</div>`}
          ${offT.length ? `<div class="hsub">À ajouter <span>${offT.length}</span></div>
            ${offT.map(([k, t]) => `<div class="card hrow off"><span class="ht"><b>${esc(t)}</b></span><button class="btn sm hadd" data-add="${esc(k)}">+ Ajouter</button></div>`).join("")}` : ""}
          <div class="two-btn"><button class="btn" id="hAll">Tout afficher</button><button class="btn" id="hReset">Ordre par défaut</button></div>`;
        $("#homeEd").querySelectorAll("[data-hv]").forEach((b) => b.addEventListener("change", () => {
          const k = b.dataset.hv; const hh = homeLayout();
          setHome({ ...hh, hidden: b.checked ? hh.hidden.filter((x) => x !== k) : [...new Set([...hh.hidden, k])] }); drawHome();
        }));
        $("#homeEd").querySelectorAll("[data-mv]").forEach((b) => b.addEventListener("click", () => {
          const d = Number(b.dataset.mv.slice(b.dataset.mv.lastIndexOf("|") + 1)), k = b.dataset.mv.slice(0, b.dataset.mv.lastIndexOf("|"));
          const keys = all.map((r) => r[0]), sub = vis.map((r) => r[0]);
          const si = sub.indexOf(k), sj = si + d; if (si < 0 || sj < 0 || sj >= sub.length) return;
          const a1 = keys.indexOf(k), a2 = keys.indexOf(sub[sj]); [keys[a1], keys[a2]] = [keys[a2], keys[a1]];
          setHome({ ...homeLayout(), order: keys }); drawHome();
        }));
        $("#homeEd").querySelectorAll("[data-add]").forEach((b) => b.addEventListener("click", () => {
          const hh = homeLayout(); setHome({ ...hh, hidden: hh.hidden.filter((x) => x !== b.dataset.add) }); drawHome(); toast("Rangée ajoutée");
        }));
        $("#rowsSeg").addEventListener("click", (e) => { const b = e.target.closest("[data-rt]"); if (!b) return; window.__rowsTab = b.dataset.rt; drawHome(); });
        $("#hAll").addEventListener("click", () => { setHome({ ...homeLayout(), hidden: [] }); drawHome(); toast("Toutes les rangées sont affichées"); });
        $("#hReset").addEventListener("click", () => { setHome({ ...homeLayout(), order: [] }); drawHome(); toast("Ordre par défaut rétabli"); });
      };
      drawHome();
      if ($("#tmdbSave")) $("#tmdbSave").addEventListener("click", async () => {
        const k = $("#tmdb").value.trim(); if (!k) return toast("Colle ta clé TMDB");
        toast("Vérification…");
        try { await tget("/configuration", {}, k); } catch (e) { return toast("Clé refusée par TMDB (" + e.message + ")", 4000); }
        LS.set("tmdb_key", k); LS.set("tmdb_t", Date.now()); cache.clear(); metaCache.clear(); changed(); syncNow();
        toast("Clé TMDB enregistrée ✓"); draw();
      });
      const td = $("#tmdbDel");
      if (td) td.addEventListener("click", () => { LS.set("tmdb_key", null); LS.set("tmdb_t", Date.now()); cache.clear(); metaCache.clear(); changed(); syncNow(); draw(); });
      const gIn = $("#gIn"); if (gIn) gIn.addEventListener("click", () => signIn("google"));
      const aIn = $("#aIn"); if (aIn) aIn.addEventListener("click", () => signIn("apple"));
      const mg = $("#mailGo"); if (mg) mg.addEventListener("click", async () => {
        const v = $("#mail").value.trim(); if (!/^[^@\s]+@[^@\s]+\.[a-z]{2,}$/i.test(v)) return toast("Adresse e-mail invalide");
        mg.disabled = true; try { await signInEmail(v); toast("E-mail envoyé ✓ Ouvre le lien sur ce téléphone.", 4500); } catch (e) { toast(e.message, 4000); } mg.disabled = false;
      });
      const seg = $("#acctSeg"); let mode = "in";
      if (seg) seg.addEventListener("click", (e) => { const b = e.target.closest("[data-m]"); if (!b) return; mode = b.dataset.m;
        seg.querySelectorAll("button").forEach((x) => x.classList.toggle("on", x === b));
        $("#aPass2").hidden = mode !== "up"; $("#aPassM").hidden = mode !== "up"; $("#aGo").textContent = mode === "up" ? "Créer mon compte" : "Se connecter";
        $("#aPass").setAttribute("autocomplete", mode === "up" ? "new-password" : "current-password"); $("#aMsg").textContent = ""; });
      const meter = (input, box) => { if (!input || !box) return; input.addEventListener("input", () => {
        const sc = passScore(input.value), pb = passProblem($("#aUser") ? $("#aUser").value : (acct() || {}).user, input.value);
        box.dataset.s = input.value ? (pb ? 0 : sc) : ""; const sp = box.querySelector("span");
        if (sp) sp.textContent = !input.value ? "" : pb || ["", "Faible", "Moyen", "Bon", "Excellent"][Math.max(1, sc)];
      }); };
      meter($("#aPass"), $("#aPassM")); meter($("#pNew"), $("#pNewM"));
      const sh = $("#aShow"); if (sh) sh.addEventListener("change", () => ["aPass", "aPass2"].forEach((k) => ($("#" + k).type = sh.checked ? "text" : "password")));
      const aGo = $("#aGo"); if (aGo) aGo.addEventListener("click", async () => {
        const u = $("#aUser").value, pw = $("#aPass").value; $("#aMsg").textContent = "";
        if (mode === "up" && pw !== $("#aPass2").value) { $("#aMsg").textContent = "Les mots de passe ne correspondent pas"; return; }
        aGo.disabled = true; aGo.textContent = "Patiente…";
        try { if (mode === "up") await acctRegister(u, pw); else await acctLogin(u, pw); toast("Connecté ✓"); draw(); }
        catch (e) { $("#aMsg").textContent = e.message.replace(/^HTTP \d+$/, "Pas de connexion internet"); aGo.disabled = false; aGo.textContent = mode === "up" ? "Créer mon compte" : "Se connecter"; }
      });
      const mm = $("#myMailGo"); if (mm) mm.addEventListener("click", async () => { try { await rpc("tvo_set_email", { p_token: acct().token, p_email: $("#myMail").value.trim() }); toast("E-mail enregistré ✓"); } catch (e) { toast(e.message, 4000); } });
      const tsc = $("#tvShowCode"); if (tsc) tsc.addEventListener("click", async () => {
        $("#tvCodeBox").innerHTML = '<div class="card">Création du code…</div>';
        try { const c = String(await pairCreate()); $("#tvCodeBox").innerHTML = `<div class="card" style="text-align:center"><div style="font-size:36px;font-weight:800;letter-spacing:.12em">${esc(c.slice(0, 3) + " " + c.slice(3))}</div><div class="small muted">Sur la télé : « J'ai un code », puis tape ces 6 chiffres. Valable 10 minutes.</div></div>`; }
        catch { $("#tvCodeBox").innerHTML = '<div class="card">Pas de connexion.</div>'; }
      });
      if ($("#aicons")) {
        const mark = async () => { let cur = null; try { cur = (await APPICON().getName()).value || null; } catch {}
          $("#aicons").querySelectorAll("[data-icon]").forEach((b) => b.classList.toggle("on", (b.dataset.icon || null) === cur)); };
        mark();
        $("#aicons").addEventListener("click", async (e) => { const b = e.target.closest("[data-icon]"); if (!b) return;
          try { if (b.dataset.icon) await APPICON().change({ name: b.dataset.icon, suppressNotification: false }); else await APPICON().reset({ suppressNotification: false }); mark();
            LS.set("icon_theme", b.dataset.icon || ""); setAmb(amb()); applyAccent(accentFor(S.profile));
            if (iconTint()) toast("Les couleurs de TVO suivent maintenant l'icône ✓", 3000); }
          catch (err) { toast("Cette icône arrivera avec la prochaine installation de l'appli.", 4500); } });
      }
      const dc = $("#dlCopy"); if (dc) dc.addEventListener("click", async () => { try { await navigator.clipboard.writeText("8626101"); toast("Code copié ✓"); } catch { toast("Code : 8626101"); } });
      const ga = $("#goAcc"); if (ga) ga.addEventListener("click", () => go("#/accounts"));
      const isn = $("#introSnd"); if (isn) isn.addEventListener("change", () => { LS.set("intro_sound", isn.checked); if (isn.checked) { introWhoosh(); setTimeout(introBoom, 600); } });
      const dG = $("#dGo"); if (dG) dG.addEventListener("click", async () => {
        if (!confirm("Supprimer définitivement ton compte et toutes tes données ?")) return;
        try { const ok = await rpc("tvo_delete_me", { p_token: acct().token, p_pass: $("#dPass").value }); if (!ok) return toast("Mot de passe incorrect");
          LS.set("acct", null); LS.del("sync_id"); toast("Compte supprimé"); route(); } catch (e) { toast(e.message, 4000); }
      });
      const ao = $("#acctOut"); if (ao) ao.addEventListener("click", () => { if (confirm("Se déconnecter du compte TVO sur ce téléphone ?")) { acctLogout(); draw(); } });
      const pShow = $("#pShow"); if (pShow) pShow.addEventListener("change", () => ["pOld", "pNew", "pNew2"].forEach((k) => ($("#" + k).type = pShow.checked ? "text" : "password")));
      const pGo = $("#pGo"); if (pGo) pGo.addEventListener("click", async () => {
        try {
          if (!$("#pOld").value) return toast("Tape ton mot de passe actuel");
          if ($("#pNew").value !== $("#pNew2").value) return toast("Les deux nouveaux mots de passe ne sont pas identiques", 3500);
          await checkNewPass(acct().user, $("#pNew").value);
          const r = await rpc("tvo_change_password", { p_user: acct().user, p_old: $("#pOld").value, p_new: $("#pNew").value });
          if (!r) return toast("Mot de passe actuel incorrect");
          if (typeof r === "string") { LS.set("sync_id", r); try { await acctLogin(acct().user, $("#pNew").value); } catch {} }
          $("#pOld").value = $("#pNew").value = $("#pNew2").value = ""; toast("Mot de passe changé ✓ Les autres appareils sont déconnectés.", 4000);
        } catch (e) { toast(e.message, 4000); }
      });
      const rGo = $("#rGo"); if (rGo) rGo.addEventListener("click", async () => {
        try { const r = await rpc("tvo_rotate", { p_user: acct().user, p_pass: $("#rPass").value });
          if (!r) return toast("Mot de passe incorrect");
          LS.set("sync_id", r); try { await acctLogin(acct().user, $("#rPass").value); } catch {} $("#rPass").value = ""; toast("Tous les autres appareils sont déconnectés ✓", 4000);
        } catch (e) { toast(e.message, 4000); }
      });
      const so = $("#signOut"); if (so) so.addEventListener("click", () => { signOut(); draw(); });
      $("#tvGo").addEventListener("click", async () => { if (await approveTv($("#tvCode").value)) $("#tvCode").value = ""; });
      $("#syncNow").addEventListener("click", async () => { $("#syncStatus").textContent = "Synchronisation…"; await syncNow(); $("#syncStatus").textContent = syncState.status; });
      if ($("#famGo")) $("#famGo").addEventListener("click", async () => {
        const box = $("#famBox"); box.innerHTML = '<div class="card">Création du code…</div>';
        try {
          const c = String(await pairCreate()); if (!/^\d{6}$/.test(c)) throw new Error();
          const link = `https://tvo-app-chi.vercel.app/#/join/${c}`;
          const q = QR(0, "M"); q.addData(link); q.make();
          box.innerHTML = `<div class="card fam-card"><div class="fam-qr">${q.createSvgTag({ cellSize: 5, margin: 2, scalable: true })}</div>
            <div class="fam-code">${esc(c.slice(0, 3) + " " + c.slice(3))}</div>
            <div class="small muted">Valable 10 minutes, pour une seule connexion. Besoin d'un autre ? Appuie à nouveau sur le bouton.</div>
            ${navigator.share ? `<button class="btn block" id="famShare">Envoyer le code</button>` : ""}</div>`;
          const sh = $("#famShare"); if (sh) sh.addEventListener("click", () => navigator.share({ title: "TVO", text: `Rejoins mon compte TVO : ouvre TVO, touche « Taper le code » et tape ${c} (valable 10 minutes). Ou ouvre ce lien : ${link}` }).catch(() => {}));
        } catch { box.innerHTML = '<div class="card">Pas de connexion, réessaie.</div>'; }
      });
      $("#syncCode").addEventListener("click", async () => {
        $("#codeBox").innerHTML = '<div class="card">Création du code…</div>';
        try { const c = String(await pairCreate());
          $("#codeBox").innerHTML = `<div class="card" style="text-align:center"><div style="font-size:36px;font-weight:800;letter-spacing:.12em">${esc(c.slice(0, 3) + " " + c.slice(3))}</div><div class="small muted">Sur l'autre appareil : Réglages › J'ai un code. Valable 10 minutes.</div></div>`;
        } catch { $("#codeBox").innerHTML = '<div class="card">Pas de connexion.</div>'; }
      });
      $("#claimGo").addEventListener("click", async () => {
        const c = $("#claim").value.replace(/\D/g, "");
        if (c.length !== 6) return toast("Le code fait 6 chiffres");
        toast("Liaison…");
        if (await pairClaim(c)) { toast("Appareils reliés ✓"); go("#/profiles"); } else toast("Code invalide ou expiré");
      });
      $("#switchP").addEventListener("click", () => go("#/profiles"));
      if ($("#addA")) $("#addA").addEventListener("click", () => go("#/addon-add"));
      app.querySelectorAll("[data-eye]").forEach((b) => b.addEventListener("click", () => { const i = $("#" + b.dataset.eye); i.type = i.type === "password" ? "text" : "password"; b.classList.toggle("on", i.type === "text"); }));
      app.querySelectorAll("[data-copy]").forEach((b) => b.addEventListener("click", async () => { try { await navigator.clipboard.writeText($("#" + b.dataset.copy).value); toast("Copié ✓"); } catch { toast("Copie impossible"); } }));
      if ($("#kSave")) $("#kSave").addEventListener("click", async () => {
        const k = $("#kTmdb").value.trim(); if (!k) return toast("Colle ta clé TMDB");
        toast("Vérification…");
        try { await tget("/configuration", {}, k); } catch (e) { return toast("Clé refusée par TMDB", 4000); }
        LS.set("tmdb_key", k); LS.set("tmdb_t", Date.now()); cache.clear(); metaCache.clear(); changed(); syncNow(); toast("Clé enregistrée ✓"); draw();
      });
      if ($("#kfSave")) $("#kfSave").addEventListener("click", async () => {
        const k = $("#kFanart").value.trim(); if (!/^[0-9a-fA-F]{32}$/.test(k)) return toast("Clé Fanart.tv invalide (32 caractères)", 4000);
        toast("Vérification…");
        let ok = false;
        try { const r = await fetch(`${TMDB_PROXY.replace("tvo-tmdb", "tvo-fanart")}?type=movie&id=tt0133093&key=${k}`); const j = await r.json(); ok = r.ok && !j.error; } catch (e) {}
        if (!ok) return toast("Clé refusée par Fanart.tv", 4000);
        LS.set("fanart_key", k); LS.set("fanart_t", Date.now()); FANART_CACHE.clear(); metaCache.clear(); changed(); syncNow(); toast("Clé Fanart.tv enregistrée ✓"); draw();
      });
      if ($("#kfDel")) $("#kfDel").addEventListener("click", () => { if (!confirm("Retirer la clé Fanart.tv ?")) return; LS.set("fanart_key", null); LS.set("fanart_t", Date.now()); FANART_CACHE.clear(); metaCache.clear(); changed(); syncNow(); draw(); });
      if ($("#kDel")) $("#kDel").addEventListener("click", () => { if (!confirm("Retirer la clé TMDB ?")) return; LS.set("tmdb_key", null); LS.set("tmdb_t", Date.now()); cache.clear(); metaCache.clear(); changed(); draw(); });
      if ($("#pman")) {
        const drawP = () => {
          $("#pman").innerHTML = S.profiles.map((pp) => { const [st, cls] = profileStatus(pp); const adm = isAdmin(pp);
            return `<div class="card pm">
              <div class="pm-top">${avatar(pp, "sm")}<span class="ht"><b>${esc(pp.name)}</b><span><span class="pstat ${cls}">${esc(st)}</span></span></span>
                ${adm ? "" : `<label class="sw mini"><input type="checkbox" data-pon="${esc(pp.id)}" ${pp.disabled ? "" : "checked"}><i></i></label>`}</div>
              ${adm ? `<div class="small muted">Le profil principal a toujours accès à tout.</div>` : ""}
              <div class="pm-btns"><button class="btn sm" data-pedit="${esc(pp.id)}">Modifier le profil</button><button class="btn sm" data-pact="${esc(pp.id)}">${ICON.play} Voir l'activité</button></div></div>`; }).join("")
            + `<button class="btn accent block" id="pAdd">${ICON.plus} Ajouter un profil</button>`;
          const upd = (id, f) => { const pp = S.profiles.find((x) => x.id === id); if (!pp) return; f(pp); pp.t = Date.now(); saveProfiles(); drawP(); };
          $("#pman").querySelectorAll("[data-pon]").forEach((b) => b.addEventListener("change", () => upd(b.dataset.pon, (pp) => { pp.disabled = !b.checked; })));
          $("#pman").querySelectorAll("[data-pact]").forEach((b) => b.addEventListener("click", () => go("#/activity/__me/" + enc(b.dataset.pact))));
          $("#pman").querySelectorAll("[data-pedit]").forEach((b) => b.addEventListener("click", () => go("#/profile/" + enc(b.dataset.pedit))));
          $("#pAdd").addEventListener("click", () => go("#/profile/new"));
        };
        drawP();
      }
      app.querySelectorAll("details.adl").forEach((d) => d.addEventListener("toggle", () => { if (d.open) openAd = d.dataset.ad; else if (openAd === d.dataset.ad) openAd = null; }));
      app.querySelectorAll("[data-pa]").forEach((b) => b.addEventListener("click", () => {
        const [i, pid] = b.dataset.pa.split("|"); const a = S.addons[+i]; const pp = S.profiles.find((x) => x.id === pid); if (!a || !pp) return;
        const off = new Set(pp.off || []); off.has(a.manifest.id) ? off.delete(a.manifest.id) : off.add(a.manifest.id);
        pp.off = [...off]; pp.t = Date.now(); if (S.profile.id === pp.id) S.profile.off = pp.off;
        saveProfiles(); cache.clear(); draw();
      }));
      app.querySelectorAll("[data-master]").forEach((b) => b.addEventListener("click", () => {
        const a = S.addons[Number(b.dataset.master)]; if (!a) return;
        a.off = !a.off; saveAddons(); cache.clear(); subCache.clear(); draw();
        toast(a.off ? `« ${a.manifest.name} » désactivé pour tout le monde` : `« ${a.manifest.name} » réactivé`);
      }));
      app.querySelectorAll("[data-share]").forEach((b) => b.addEventListener("click", async () => {
        const a = S.addons[Number(b.dataset.share)]; if (!a) return;
        const l = shareUrls(); LS.set("share_urls", l.includes(a.url) ? l.filter((u) => u !== a.url) : [...l, a.url]);
        await publishShared(); toast(l.includes(a.url) ? "Add-on retiré du partage" : "Add-on partagé avec les comptes autorisés ✓"); draw();
      }));
      app.querySelectorAll("[data-sp]").forEach((b) => b.addEventListener("click", () => {
        const [i, j] = b.dataset.sp.split("|").map(Number); [S.addons[i], S.addons[j]] = [S.addons[j], S.addons[i]]; saveAddons(); subCache.clear(); draw();
      }));
      app.querySelectorAll("[data-up]").forEach((b) => b.addEventListener("click", () => {
        const i = Number(b.dataset.up); const [x] = S.addons.splice(i, 1); S.addons.splice(i - 1, 0, x); saveAddons(); draw();
      }));
      app.querySelectorAll("[data-rm]").forEach((b) => b.addEventListener("click", () => {
        const a = S.addons[Number(b.dataset.rm)];
        if (!confirm(`Retirer « ${a.manifest.name} » ?`)) return;
        S.addons.splice(Number(b.dataset.rm), 1); saveAddons(); cache.clear(); draw();
      }));
      app.querySelectorAll("[data-rf]").forEach((b) => b.addEventListener("click", async () => {
        const i = Number(b.dataset.rf); toast("Actualisation…");
        try { const n = await installAddon(S.addons[i].url); if (S.addons[i].off) n.off = true; S.addons[i] = n; saveAddons(); cache.clear(); toast("Add-on à jour ✓"); draw(); }
        catch (e) { toast("Impossible d'actualiser (" + e.message + ")"); }
      }));
      app.querySelectorAll("[data-sp]").forEach((b) => b.addEventListener("click", () => { const sp = LS.get("subpref", { size: 1, box: false }); const k = b.dataset.sp, v = b.dataset.v;
        sp[k] = k === "size" ? Number(v) : k === "box" ? v === "1" : k === "edge" ? Number(v) : v; LS.set("subpref", sp); draw(); }));
      app.querySelectorAll("[data-qp]").forEach((b) => b.addEventListener("click", () => { LS.set("qpref", { v: b.dataset.qp, t: Date.now() }); syncNow(); draw(); }));
      app.querySelectorAll("[data-pl]").forEach((b) => b.addEventListener("click", () => { S.player = b.dataset.pl; LS.set("player", S.player); draw(); }));
      app.querySelectorAll("[data-mpv]").forEach((b) => b.addEventListener("click", () => { LS.set("mpv", b.dataset.mpv === "true"); draw(); }));
      $("#upd").addEventListener("click", async () => {
        toast("Recherche…");
        const r = await checkUpdate(); if (r) showUpdateBanner(r, true); else toast("TVO est à jour");
      });
    };
    draw();
  }

  function screenAddonAdd() {
    setTabs(null);
    app.innerHTML = header("Ajouter un add-on", `<button class="icon-btn" onclick="history.back()" aria-label="Retour">${ICON.back}</button>`) + `
      <div class="list" style="margin-top:8px">
        <input class="field" id="url" type="url" inputmode="url" autocapitalize="off" autocorrect="off" spellcheck="false" placeholder="Add-on (…/manifest.json) ou liste M3U (….m3u)">
        <button class="btn primary block" id="ok">${ICON.plus} Installer</button>
        <button class="btn block" id="paste">Coller depuis le presse-papiers</button>
        <div id="msg" class="small" style="color:var(--cyan)"></div>
      </div>
      <h2 class="section-title section"><span>Suggestions</span></h2>
      <p class="pad small muted" style="margin-top:-4px">Une sélection compatible avec TVO, classée selon ce que tu veux faire.</p>
      <div class="list">${SUG_GROUPS.map(([g, why]) => [g, why, SUGGESTIONS.filter((x) => x[3] === g)]).filter(([, , l]) => l.length).map(([g, why, l]) =>
        `<div class="sug-head"><b>${esc(g)}</b><span class="small muted">${esc(why)}</span></div>` + l.map(([u, n, d, , tag]) => {
          const inst = S.addons.some((a) => a.url === u || a.url === normalize(u));
          return `<div class="card sug"><div style="flex:1;min-width:0"><b>${esc(n)}</b>${tag ? ` <span class="tag">${esc(tag)}</span>` : ""}<div class="small muted">${esc(d)}</div></div>
            <button class="btn ${inst ? "" : "primary"}" data-s="${esc(u)}" ${inst ? "disabled" : ""}>${inst ? "✓ Installé" : "Installer"}</button></div>`;
        }).join("")).join("")}</div>
      <p class="pad small muted">Les chaînes TV et la télé en direct ne sont pas prises en charge.</p>`;
    const install = async (u) => {
      if (!u.trim()) return;
      $("#msg").textContent = "Installation…";
      try {
        const a = await installAddon(u);
        const i = S.addons.findIndex((x) => x.manifest.id === a.manifest.id || x.url === a.url);
        if (i >= 0) { if (S.addons[i].off) a.off = true; S.addons[i] = a; } else S.addons.push(a);
        saveAddons(); cache.clear(); toast(`« ${a.manifest.name} » installé`); history.back();
      } catch (e) { $("#msg").textContent = "Impossible d'installer : vérifie l'adresse (" + e.message + ")."; }
    };
    $("#ok").addEventListener("click", () => install($("#url").value));
    $("#paste").addEventListener("click", async () => { try { $("#url").value = await navigator.clipboard.readText(); } catch { toast("Colle l'adresse dans le champ"); } });
    app.querySelectorAll("[data-s]").forEach((b) => b.addEventListener("click", () => install(b.dataset.s)));
  }

  // ------------------------------------------------------------------ lecture
  function externalUrl(url) {
    if (S.player === "vlc") return isIOS ? "vlc-x-callback://x-callback-url/stream?url=" + enc(url) : "vlc://" + url;
    if (S.player === "infuse") return "infuse://x-callback-url/play?url=" + enc(url);
    return null;
  }

  // Lien web : la lecture se fait uniquement dans VLC ou Infuse. Safari ne dit pas si une appli est
  // installée : si la page reste visible après l'essai, on propose de télécharger VLC ou Infuse.
  const STORE_LINKS = { vlc: "https://apps.apple.com/app/vlc-for-mobile/id650377962", infuse: "https://apps.apple.com/app/infuse/id1136220934" };
  // Une transition de page restée en cours (ancienne et nouvelle image superposées) est arrêtée
  // au départ vers VLC et au retour dans Safari.
  function clearStuckTransition() {
    try { if (document.activeViewTransition) document.activeViewTransition.skipTransition(); } catch { /* */ }
    document.documentElement.removeAttribute("data-vt");
  }
  document.addEventListener("visibilitychange", () => { if (!document.hidden) clearStuckTransition(); });
  window.addEventListener("pageshow", clearStuckTransition);
  function openExternalOnWeb(url) {
    clearStuckTransition();
    const app = externalUrl(url) || (isIOS ? "vlc-x-callback://x-callback-url/stream?url=" + enc(url) : "vlc://" + url);
    if (!isIOS) { location.href = app; return; }
    let opened = false;
    const onVis = () => { if (document.hidden) opened = true; };
    document.addEventListener("visibilitychange", onVis);
    location.href = app;
    setTimeout(() => {
      document.removeEventListener("visibilitychange", onVis);
      if (!opened && !document.hidden) showInstallSheet(url);
    }, 1800);
  }
  function showInstallSheet(url) {
    if (document.getElementById("webext")) return;
    const d = document.createElement("div");
    d.id = "webext"; d.className = "webext"; d.setAttribute("role", "dialog"); d.setAttribute("aria-modal", "true");
    d.innerHTML = `<div class="webext-card">
      <h2>Il faut VLC ou Infuse pour lire ce film</h2>
      <p>Le navigateur ne lit pas ce format. Installe l'une de ces applis gratuites, puis reviens ici et relance la lecture.</p>
      <a class="btn primary" href="${STORE_LINKS.vlc}" target="_blank" rel="noopener">Télécharger VLC</a>
      <a class="btn" href="${STORE_LINKS.infuse}" target="_blank" rel="noopener">Télécharger Infuse</a>
      <button class="btn" id="webextTry" type="button">J'ai déjà VLC ou Infuse : réessayer</button>
      <button class="btn" id="webextClose" type="button">Fermer</button>
    </div>`;
    document.body.appendChild(d);
    d.querySelector("#webextTry").addEventListener("click", () => { d.remove(); openExternalOnWeb(url); });
    d.querySelector("#webextClose").addEventListener("click", () => d.remove());
  }

  async function playStream(m, s, videoId) {
    if (!s.url && s.externalUrl) { window.open(s.externalUrl, "_blank"); return; }
    // WebTVO ordinateur : lecteur vidéo intégré compatible navigateur (HLS + MP4/MKV H.264), pas de lecteur externe.
    const ext = externalUrl(s.url);
    if (ext || (s.needsHeaders && !MPV())) {
      if (!ext) toast("Cette source demande un lecteur externe (VLC).");
      location.href = ext || ("vlc://" + s.url);
      return;
    }
    const v = m.videos.find((x) => x.id === videoId);
    const p = S.prog.find((x) => x.videoId === videoId);
    // Les sous-titres ne retardent jamais le lancement : 5 s maximum (préchargés dès la liste des sources), sinon on démarre sans
    const extra = await Promise.race([subtitles(m.type, videoId).catch(() => []), sleep(5000).then(() => [])]);
    const subs = mergeSubs([s.subtitles, extra]);
    window.TVO_AUDIO_CONTEXT = { videoId, addonName: s.addonName || "" };
    openPlayer({ m, s, v, videoId, start: p && !finished(p) && fraction(p) > 0.02 ? p.position / 1000 : 0, subs });
  }

  const LANG = { fr: "Français", fre: "Français", fra: "Français", "fr-fr": "Français", "fr-ca": "Français", "fr-be": "Français",
    en: "Anglais", eng: "Anglais", es: "Espagnol", spa: "Espagnol",
    de: "Allemand", ger: "Allemand", it: "Italien", ita: "Italien", pt: "Portugais", por: "Portugais", ar: "Arabe", ara: "Arabe" };
  const srtToVtt = (t) => "WEBVTT\n\n" + t.replace(/\r/g, "").replace(/(\d\d:\d\d:\d\d),(\d\d\d)/g, "$1.$2");

  /** Objet qui imite un <video> mais pilote le lecteur MPV natif : les commandes TVO restent les mêmes. */
  /** Rotation de l'écran : iPhone via le module natif, Android via l'API du navigateur. */
  let orientT = null;
  function setOrient(mode) {
    // Changement de source / épisode suivant : on ne repasse pas en portrait entre deux vidéos
    clearTimeout(orientT);
    if (mode === "portrait") { orientT = setTimeout(() => applyOrient("portrait"), 600); return; }
    applyOrient(mode);
  }
  function applyOrient(mode) {
    try {
      const P = window.Capacitor && Capacitor.isPluginAvailable && Capacitor.isPluginAvailable("TvoMpv") && Capacitor.Plugins.TvoMpv;
      if (P && P.setOrientation) { P.setOrientation({ mode }).catch(() => {}); return; }
      if (screen.orientation) {
        if (mode === "landscape" && screen.orientation.lock) screen.orientation.lock("landscape").catch(() => {});
        else if (screen.orientation.unlock) screen.orientation.unlock();
      }
    } catch { /* */ }
  }
  let mpvVid = null;
  class MpvVideo extends EventTarget {
    constructor() {
      super();
      this.P = Capacitor.Plugins.TvoMpv; this.paused = false; this._t = 0; this._d = NaN; this._rate = 1; this.readyState = 0;
      this._tracks = []; this.alive = true; this._fit = "contain"; this._playing = false; this._buf = true;
      const me = this;
      this.style = { get objectFit() { return me._fit; }, set objectFit(v) { me._fit = v; me.P.setFit({ mode: v }); } };
    }
    _emit(n) { if (this.alive) this.dispatchEvent(new Event(n)); }
    get currentTime() { return this._t; }
    set currentTime(v) { this._t = Math.max(0, v); this.P.seek({ position: this._t }); this._emit("timeupdate"); }
    get duration() { return this._d; }
    get playbackRate() { return this._rate; }
    set playbackRate(v) { this._rate = v; this.P.setSpeed({ rate: v }); }
    play() { this.P.play(); this.paused = false; this._emit("play"); return Promise.resolve(); }
    pause() { this.P.pause(); this.paused = true; this._emit("pause"); }
    get textTracks() {
      return this._tracks.filter((t) => t.type === "sub").map((t) => {
        const me = this; const o = { language: t.lang, label: [t.title, t.codec ? t.codec.toUpperCase() : ""].filter(Boolean).join(" · "), cues: null };
        Object.defineProperty(o, "mode", { get: () => (t.selected ? "showing" : "disabled"),
          set: (v) => { if (v === "showing") { me._tracks.forEach((x) => x.type === "sub" && (x.selected = x === t)); me.P.setSub({ id: String(t.id) }); }
            else if (t.selected) { t.selected = false; me.P.setSub({ id: "no" }); } } });
        return o; });
    }
    get audioTracks() {
      return this._tracks.filter((t) => t.type === "audio").map((t) => {
        const me = this; const ch = t.channels >= 6 ? " 5.1" : "";
        const o = { language: t.lang, label: [t.title, (t.codec || "").toUpperCase() + ch].filter(Boolean).join(" · ") };
        Object.defineProperty(o, "enabled", { get: () => t.selected,
          set: (v) => { if (v) { me._tracks.forEach((x) => x.type === "audio" && (x.selected = x === t)); me.P.setAudio({ id: String(t.id) }); } } });
        return o; });
    }
    async start(url, start, headers, subs) {
      this._sourceUrl = url;
      this._h = await this.P.addListener("mpvEvent", (e) => {
        if (!this.alive) return;
        if (e.tracks) { this._tracks = e.tracks; saveAudioVerification(this._sourceUrl, e.tracks, window.TVO_AUDIO_CONTEXT); }
        if (e.type === "loaded") { this.readyState = 1; this._emit("loadedmetadata_pending"); }
        else if (e.type === "error") { this._emit("error"); }
        else if (e.type === "ended") { this._emit("ended"); }
      });
      this._poll = setInterval(() => this._tick(), 400);
      await this.P.open({ url, start: start || 0, headers: headers || {}, subtitles: subs || [], title: (window.TVO_NOW && window.TVO_NOW.title) || "TVO", poster: (window.TVO_NOW && window.TVO_NOW.poster) || "" });
      this._emit("loadstart");
    }
    async _tick() {
      if (!this.alive) return;
      let st; try { st = await this.P.getState(); } catch { return; }
      if (!this.alive || !st || !st.active) return;
      if (st.duration > 0 && !(this._d > 0)) { this._d = st.duration; this.readyState = 4; this._emit("durationchange"); this._emit("loadedmetadata"); }
      else if (st.duration > 0) this._d = st.duration;
      this._t = st.time || 0;
      if (st.paused !== this.paused) { this.paused = st.paused; this._emit(st.paused ? "pause" : "play"); }
      if (st.buffering !== this._buf) { this._buf = st.buffering; this._emit(st.buffering ? "waiting" : "canplay"); }
      if (!st.buffering && !st.paused && this._t > 0 && !this._playing) { this._playing = true; this._emit("playing"); }
      if (st.eof && !this._ended && this._d > 0) { this._ended = true; this._emit("ended"); }
      this._emit("timeupdate");
    }
    destroy() {
      this.alive = false; clearInterval(this._poll);
      if (this._h) try { this._h.remove(); } catch { /* */ }
      this.P.close().catch(() => {});
    }
  }

  /** Lien expiré : on redemande le même fichier à son add-on. Null si introuvable ou si l'add-on redonne le même lien. */
  async function freshLink(ctx) {
    const { m, s } = ctx, n = (x) => String(x || "").toLowerCase().replace(/[^\p{L}\p{N}]/gu, "");
    const all = myAddons().filter((x) => supports(x, "stream", m.type, ctx.videoId)), own = all.filter((x) => x.manifest.name === s.addonName);
    const got = []; // add-on renommé depuis : on les redemande tous
    await Promise.race([sleep(10000), Promise.all((own.length ? own : all).map(async (a) => {
      srcCache.delete(`${a.url}|${m.type}|${ctx.videoId}`);
      got.push(...await srcFetch(a, m.type, ctx.videoId, true).catch(() => []));
    }))]);
    const items = got.slice();
    const same = items.filter((x) => x.url && n(x.name + x.title) === n(s.name + (s.title || "")));
    if (same.some((x) => x.url === s.url)) return null;
    return same.length === 1 ? same[0] : same.find((x) => s.bingeGroup && x.bingeGroup === s.bingeGroup) || null;
  }
  /** Coupure : quelle source relancer ? Même lien, puis lien neuf, puis une autre source de la même langue ; null = on affiche le message. */
  async function recoverSource(ctx) {
    const R = ctx.rec; if (ctx.offline || ctx.m.type === "tv" || !/^https?:/i.test(ctx.s.url || "")) return null;
    // Plus d'Internet : aucune source ne marchera, on attend qu'il revienne (10 minutes au plus)
    if (navigator.onLine === false) toast("Pas de connexion Internet. Le film reprendra tout seul…", 5000);
    for (let i = 0; i < 300 && navigator.onLine === false; i++) await sleep(2000);
    const step = R.n++;
    if (!R.started) return step === 0 ? freshLink(ctx) : null;
    if (step === 0) { await sleep(1000); return ctx.s; }
    if (step === 1) return (await freshLink(ctx)) || ctx.s;
    const nx = relaySource(ctx);
    if (nx) toast("Cette source ne répond plus, une autre prend le relais au même endroit…", 4000);
    return nx;
  }

  let hls = null;
  function closePlayer() {
    if (mpvVid) { mpvVid.destroy(); mpvVid = null; }
    document.documentElement.classList.remove("mpv-on");
    const el = $("#player");
    if (el._save) el._save();
    if (hls) { hls.destroy(); hls = null; }
    el.innerHTML = ""; el.hidden = true;
    document.body.style.overflow = "";
    setOrient("portrait");
    if (DLP()) setTimeout(() => dlSmart(), 800);
  }

  /** Téléphone Android : lecteur natif (comme la télé) qui permet de choisir la langue audio et lit le son Dolby.
   *  Présent à partir de l'appli Android 1.0.301 ; avant, on garde le lecteur intégré. */
  const EXO = () => !MPV() && !!(window.Capacitor && Capacitor.getPlatform && Capacitor.getPlatform() === "android" && Capacitor.isPluginAvailable && Capacitor.isPluginAvailable("TvoExo") && LS.get("exo", true));

  // ---- « Quoi regarder ? » (tout sauf la télé) : une envie, puis sur téléphone et tablette une carte par film à glisser (à droite j'aime, à gauche je passe) ; sur ordinateur, une grille.
  /** Les envies. Même tableau que la télé (Moods.kt), garder les deux identiques : « g » genres exigés, « no » genres refusés, « min » note minimale. */
  const SOI_MOODS = [
    { id: "rire", t: "Rire", sub: "Des comédies", g: [35], no: [18, 27, 53, 80, 99, 10752], min: 6, c: "#f59e0b,#c2410c" },
    { id: "peur", t: "Peur", sub: "Des films d'horreur", g: [27], no: [35, 16, 10751, 99], min: 6, c: "#475569,#0f172a" },
    { id: "suspense", t: "Suspense", sub: "Thrillers et enquêtes", g: [53], no: [27, 35, 16, 10751, 10749, 99], min: 6.3, c: "#0f766e,#134e4a" },
    { id: "action", t: "Action", sub: "Ça bouge", g: [28], no: [35, 16, 10751, 27, 10749, 99], min: 6, c: "#dc2626,#6d28d9" },
    { id: "romance", t: "Romance", sub: "Des histoires d'amour", g: [10749], no: [27, 53, 80, 28, 10752, 16, 878, 99], min: 6.2, c: "#db2777,#7c3aed" },
    { id: "emotion", t: "Émotion", sub: "Des drames forts", g: [18], no: [27, 53, 28, 16, 80, 35, 878, 99], min: 7, c: "#4f46e5,#1e3a8a" },
    { id: "famille", t: "En famille", sub: "Pour tous les âges", g: [10751], no: [27, 53, 80, 10752, 99], min: 6, c: "#16a34a,#0369a1" },
    { id: "anime", t: "Dessins animés", sub: "Pour petits et grands", g: [16, 10751], no: [27, 53, 80, 10752, 99], min: 6, c: "#0d9488,#4d7c0f" },
    { id: "aventure", t: "Aventure", sub: "Partir loin", g: [12], no: [27, 16, 35, 53, 80, 99], min: 6, c: "#ea580c,#a16207" },
    { id: "evasion", t: "Évasion", sub: "Science-fiction", g: [878], no: [27, 35, 16, 10749, 10751, 99], min: 6, c: "#2563eb,#0e7490" },
  ];
  /** Profil Kids : toujours croisé avec le genre Famille, et chaque film vérifié par la règle 0 à 8 ans (filterKids). */
  const SOI_KNO = [27, 53, 80, 18, 10749, 10752, 99];
  const SOI_KIDS = [
    { id: "famille", t: "En famille", sub: "Pour tous", g: [10751], no: SOI_KNO, min: 0, c: "#16a34a,#0369a1" },
    { id: "rire", t: "Rire", sub: "Des comédies", g: [35, 10751], no: SOI_KNO, min: 0, c: "#f59e0b,#c2410c" },
    { id: "anime", t: "Dessins animés", sub: "Animation", g: [16, 10751], no: SOI_KNO, min: 0, c: "#0d9488,#4d7c0f" },
    { id: "aventure", t: "Aventure", sub: "En route", g: [12, 10751], no: SOI_KNO, min: 0, c: "#ea580c,#a16207" },
    { id: "magie", t: "Magie", sub: "Fantastique", g: [14, 10751], no: SOI_KNO, min: 0, c: "#7c3aed,#1d4ed8" },
  ];
  const SOI_XMAS_KW = "207317"; // mot-clé TMDB « christmas » : pas de Noël hors saison
  /** Contrôle final, film par film : tous les genres de l'envie, aucun genre refusé. */
  const moodOk = (mood, o) => { const g = gids(o); return mood.g.every((x) => g.includes(x)) && !mood.no.some((x) => g.includes(x)); };
  const SOI_DURS = [[60, "1 h max"], [90, "1 h 30 max"], [120, "2 h max"], [150, "2 h 30 max"], [180, "3 h max"], [0, "Peu importe"]];
  const soiMax = () => { const n = Number(LS.get("soiree_max", 120)); return Number.isFinite(n) ? n : 120; };
  /** Coups de cœur et films passés, par profil (la page Kids d'un profil adulte a les siens). */
  const soiKey = (what, kids) => `soi_${what}:${(S.profile && S.profile.id) || "0"}${kids && !kidsNow() ? ":kids" : ""}`;
  const soiLikes = (kids) => { const l = LS.get(soiKey("likes", kids), []); return Array.isArray(l) ? l : []; };
  const soiSetLikes = (kids, l) => LS.set(soiKey("likes", kids), l.slice(0, 60));
  const soiPass = (kids) => { const l = LS.get(soiKey("pass", kids), []); return Array.isArray(l) ? l : []; };
  const soiSetPass = (kids, l) => LS.set(soiKey("pass", kids), l.slice(0, 300));
  /** Films proches d'un film aimé, dans la même envie, prêts à devenir des cartes. */
  async function soiSimilar(film, mood, kids) {
    let l = (await similarTitles("movie", film.id, kids)).filter((o) => featured(o) && (!mood || moodOk(mood, o)));
    if (kids) { const ok = new Set((await filterKids(l.map((o) => tpreview(o, "movie")))).map((x) => x.id)); l = l.filter((o) => ok.has("tmdb:movie:" + o.id)); }
    return l;
  }
  const soiHead = (title, extra = "") => header(title, `<button class="icon-btn" onclick="history.back()" aria-label="Retour">${ICON.back}</button>${extra}`, ICON.moon);

  function screenSoiree(forKids, view) {
    const kids = !!forKids || kidsNow();
    setTabs(kids ? "kids" : "home");
    const moods = kids ? SOI_KIDS : SOI_MOODS, base = `#/soiree/${kids ? "kids" : "tous"}`;
    if (view === "coeurs") return soiHearts(kids);
    if (view === "mix") return soiDeck(kids, soiMix(kids));
    const mood = moods.find((m) => m.id === view);
    if (mood) return soiDeck(kids, mood);
    // --- Page des envies
    const genresAll = kids ? ["Family", "Animation", "Comedy", "Adventure", "Fantasy"] : Object.keys(TMDB.MOVIE);
    let genres = soiGenres(kids, genresAll), maxMin = soiMax();
    const likes = soiLikes(kids);
    app.innerHTML = soiHead("Quoi regarder ?") + `<div class="pad soi-page">
      <p class="soi-sub">${kids ? "Choisis une envie : TVO te propose des films pour enfants." : "Choisis une envie : TVO te propose des films qui y correspondent."}</p>
      <div class="soi-moods">${moods.map((m) => `<button class="soi-mood" data-m="${m.id}" style="--c1:${m.c.split(",")[0]};--c2:${m.c.split(",")[1]}"><b>${esc(m.t)}</b><span>${esc(m.sub)}</span></button>`).join("")}
        <button class="soi-mood soi-surprise" data-m="*"><b>Surprends-moi</b><span>Une envie tirée au hasard</span></button></div>
      ${likes.length ? `<a class="soi-hearts" href="${base}/coeurs"><span class="soi-hearts-p">${likes.slice(0, 3).map((l) => (l.poster ? `<img src="${esc(l.poster)}" alt="" loading="lazy" decoding="async">` : "")).join("")}</span>
        <span class="soi-hearts-t"><b>Tes coups de cœur</b><small>${likes.length} film${likes.length > 1 ? "s" : ""}, avec des idées qui leur ressemblent</small></span>${SOI_I.next}</a>` : ""}
      <h2 class="soi-h">Durée maximale</h2><div class="qchips" id="soiDur"></div>
      <details class="soi-more"><summary>Mélanger plusieurs genres</summary>
<<<<<<< HEAD
        <div id="soiCtl" class="soi-panel"></div>
        <button class="btn primary big soi-go" id="soiGo">Trouver 6 films</button></details></div>`;
    const ctl = $("#soiCtl"), res = $("#soiRes"), dur = $("#soiDur");
    const drawDur = () => { dur.innerHTML = durs.map(([v, l]) => `<button class="qchip ${v === maxMin ? "on" : ""}" data-d="${v}"><span>${l}</span></button>`).join("");
      dur.querySelectorAll("[data-d]").forEach((b) => b.addEventListener("click", () => { maxMin = Number(b.dataset.d); LS.set("soiree_max", maxMin); drawDur(); })); };
    drawDur();
    const drawCtl = () => {
      ctl.innerHTML = `<h3 class="soi-h">Genres</h3><div class="qchips">${(kidsMode ? KIDS_GENRES : Object.keys(TMDB.MOVIE)).map((g) => `<button class="qchip ${genres.includes(g) ? "on" : ""}" data-g="${esc(g)}"><span>${esc(genreLabel(g))}</span></button>`).join("")}</div>`;
      ctl.querySelectorAll("[data-g]").forEach((b) => b.addEventListener("click", () => { const g = b.dataset.g;
        if (genres.includes(g)) { if (genres.length > 1) genres = genres.filter((x) => x !== g); } else genres = [...genres, g];
        LS.set("quoi_genres", genres); drawCtl(); }));
    };
    drawCtl();
    const fmtDur = (min) => (min >= 60 ? Math.floor(min / 60) + " h " + String(min % 60).padStart(2, "0") : min + " min");
    const meta = ({ m, rt }) => [m.imdbRating ? "★ " + esc(m.imdbRating) : "", rt ? fmtDur(rt) : "", m.releaseInfo ? esc(m.releaseInfo) : ""].filter(Boolean).join(" · ");
    let busy = false;
    async function search(gs) {
      if (busy) return; busy = true; res.innerHTML = `<div class="soi-wait">Recherche en cours…</div>`;
      try {
        // Kids : toujours croisé avec « Famille », sinon « Rire » proposerait des comédies pour adultes
        const ids = [...new Set([...gs.map((g) => TMDB.MOVIE[g]), ...(kidsMode ? [10751] : [])])];
        const params = { with_genres: ids.join(","), sort_by: "popularity.desc", "vote_count.gte": kidsMode ? "50" : "150", page: String(1 + Math.floor(Math.random() * 3)) };
        if (kidsMode) Object.assign(params, KIDS_G, { without_genres: "27,53,80,10749,10752" });
        if (maxMin) params["with_runtime.lte"] = String(maxMin);
        let d = await tget("/discover/movie", params);
        // Kids : moins de films, la page tirée au hasard peut être vide
        if (kidsMode && !(d.results || []).length) d = await tget("/discover/movie", { ...params, page: "1" });
        let cand = (d.results || []).filter((o) => o.poster_path && featured(o)).slice(0, 20);
        if (kidsMode) { const ok = new Set((await filterKids(cand.map((o) => tpreview(o, "movie")))).map((x) => x.id)); cand = cand.filter((o) => ok.has("tmdb:movie:" + o.id)); }
        const films = await Promise.all(cand.map(async (o) => {
          const rt = await tget("/movie/" + o.id).then((x) => x.runtime || null).catch(() => null);
          return { m: tpreview(o, "movie"), rt };
        }));
        const pick = films.filter((f) => f.m && (!maxMin || (f.rt != null && f.rt <= maxMin))).sort(() => Math.random() - 0.5).slice(0, 7);
        if (!pick.length) { res.innerHTML = `<div class="empty">Aucun film trouvé pour ce choix.<br>Essaie une autre envie ou une durée plus longue.</div>`; return; }
        const [top, ...rest] = pick;
        res.innerHTML = `<h3 class="soi-h">Notre choix ce soir</h3>
          <div class="soi-hero">${posterHTML(top.m)}<div class="soi-hero-i"><b>${esc(top.m.name)}</b><span>${meta(top)}</span>
            <button class="btn primary" data-open="${esc(top.m.type)}|${esc(top.m.id)}">Voir la fiche</button>
            <button class="btn" id="soiAgain">Un autre film</button></div></div>
          ${rest.length ? `<h3 class="soi-h">Autres idées</h3><div class="soi-grid">${rest.map((f) => `<div class="soi-card">${posterHTML(f.m)}${f.m.imdbRating ? `<i class="soi-r">★ ${esc(f.m.imdbRating)}</i>` : ""}<b>${esc(f.m.name)}</b><span>${meta({ m: { ...f.m, imdbRating: "" }, rt: f.rt })}</span></div>`).join("")}</div>` : ""}`;
        const ag = $("#soiAgain"); if (ag) ag.addEventListener("click", () => search(gs));
        const hero = res.querySelector(".soi-hero"); if (hero && hero.scrollIntoView) hero.scrollIntoView({ block: "center", behavior: "smooth" });
      } catch { res.innerHTML = `<div class="empty">Recherche impossible (connexion ?). Réessaie.</div>`; }
      finally { busy = false; }
=======
        <div class="soi-panel"><div class="qchips" id="soiGen"></div>
        <button class="btn primary big soi-go" id="soiGo">Voir les films</button></div></details></div>`;
    const dur = $("#soiDur"), gen = $("#soiGen");
    const drawDur = () => { dur.innerHTML = SOI_DURS.map(([v, l]) => `<button class="qchip ${v === maxMin ? "on" : ""}" aria-pressed="${v === maxMin}" data-d="${v}"><span>${l}</span></button>`).join(""); };
    dur.addEventListener("click", (e) => { const b = e.target.closest("[data-d]"); if (!b) return; maxMin = Number(b.dataset.d); LS.set("soiree_max", maxMin); drawDur(); });
    const drawGen = () => { gen.innerHTML = genresAll.map((g) => `<button class="qchip ${genres.includes(g) ? "on" : ""}" aria-pressed="${genres.includes(g)}" data-g="${esc(g)}"><span>${esc(genreLabel(g))}</span></button>`).join(""); };
    gen.addEventListener("click", (e) => { const b = e.target.closest("[data-g]"); if (!b) return; const g = b.dataset.g;
      if (genres.includes(g)) { if (genres.length > 1) genres = genres.filter((x) => x !== g); } else genres = [...genres, g];
      LS.set("quoi_genres", genres); drawGen(); });
    drawDur(); drawGen();
    // Une envie choisie à la main repart de zéro ; en revenant d'une fiche, on retrouve la même carte.
    const open = (id, surprise) => { SOI_DECKS.delete(soiDeckKey(kids, id)); soiSurprise = !!surprise; go(`${base}/${id}`); };
    app.querySelectorAll(".soi-mood").forEach((b) => b.addEventListener("click", () => (b.dataset.m === "*" ? open(moods[Math.floor(Math.random() * moods.length)].id, true) : open(b.dataset.m))));
    $("#soiGo").addEventListener("click", () => open("mix"));
  }
  function soiGenres(kids, all) {
    let l = LS.get("quoi_genres", null); if (!Array.isArray(l)) l = [];
    l = l.filter((g) => all.includes(g) && TMDB.MOVIE[g]);
    return l.length ? l : [kids ? "Family" : "Comedy"];
  }
  /** Mélange libre : les genres cochés, tous présents. Seul le Kids garde ses interdits. */
  function soiMix(kids) {
    const l = soiGenres(kids, kids ? ["Family", "Animation", "Comedy", "Adventure", "Fantasy"] : Object.keys(TMDB.MOVIE));
    return { id: "mix", t: l.map(genreLabel).join(" + "), g: [...new Set([...l.map((g) => TMDB.MOVIE[g]), ...(kids ? [10751] : [])])], no: kids ? SOI_KNO : [], min: kids ? 0 : 5.5 };
  }

  const SOI_I = {
    no: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6 6 18"/></svg>',
    yes: '<svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M12 20.6s-7.6-4.8-9.4-9.4C1.2 7.4 3.6 4.2 7 4.2c2 0 3.7 1 5 2.8 1.3-1.8 3-2.8 5-2.8 3.4 0 5.8 3.2 4.4 7-1.8 4.6-9.4 9.4-9.4 9.4z"/></svg>',
    undo: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M8 5 4 9l4 4"/><path d="M4 9h10a6 6 0 0 1 0 12h-3"/></svg>',
    info: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M12 11v5.5M12 7.6v.1"/></svg>',
    next: '<svg class="soi-next" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m9 5 7 7-7 7"/></svg>',
  };
  const SOI_DECKS = new Map(); // paquets en cours : on retrouve la même carte en revenant d'une fiche
  const soiDeckKey = (kids, id) => `${(S.profile && S.profile.id) || "0"}|${kids ? "k" : "a"}|${id}`;
  let soiSurprise = false;

  /** Pages de films TMDB pour une envie, triées et vérifiées, sans ceux déjà aimés ou passés. */
  async function soiLoad(d) {
    const { mood, kids } = d, base = { with_genres: mood.g.join(","), without_genres: mood.no.join(","), sort_by: "popularity.desc", "vote_count.gte": kids ? "50" : "300", "with_runtime.gte": "40" };
    if (!base.without_genres) delete base.without_genres;
    if (mood.min) base["vote_average.gte"] = String(mood.min);
    if (d.max) base["with_runtime.lte"] = String(d.max);
    if (kids) Object.assign(base, KIDS_G);
    if (!xmasTime()) base.without_keywords = SOI_XMAS_KW;
    for (let n = 0; n < 6 && !d.done; n++) { // pages presque vides une fois triées : on continue un peu
      const page = d.pages.length ? d.pages.shift() : ++d.last;
      const r = await tget("/discover/movie", { ...base, page: String(page) });
      if (!d.total) { d.total = Math.min(r.total_pages || 1, 25); // premières pages dans le désordre : pas toujours les mêmes films
        d.pages = Array.from({ length: Math.min(d.total, 8) }, (_, i) => i + 1).filter((p) => p !== page).sort(() => Math.random() - 0.5); d.last = Math.min(d.total, 8); }
      let l = (r.results || []).filter((o) => o.poster_path && featured(o) && moodOk(mood, o) && !d.seen.has(o.id));
      if (kids && l.length) { const ok = new Set((await filterKids(l.map((o) => tpreview(o, "movie")))).map((x) => x.id)); l = l.filter((o) => ok.has("tmdb:movie:" + o.id)); }
      l.forEach((o) => d.seen.add(o.id));
      d.queue.push(...l.sort(() => Math.random() - 0.5).map((o) => ({ o })));
      if (!d.pages.length && d.last >= d.total) d.done = true;
      if (l.length > 2) break;
>>>>>>> claude/tvo-retours
    }
  }

  function soiDeck(kids, mood) {
    const key = soiDeckKey(kids, mood.id), sig = JSON.stringify([mood.g, soiMax()]);
    let d = SOI_DECKS.get(key);
    if (!d || d.sig !== sig) {
      d = { sig, mood, kids, max: soiMax(), queue: [], back: [], pages: [1], last: 0, total: 0, done: false, surprise: soiSurprise, seen: new Set([...soiLikes(kids).map((x) => x.id), ...soiPass(kids)]) };
      SOI_DECKS.set(key, d);
    }
    soiSurprise = false;
    if (!matchMedia("(max-width: 1023px)").matches) return soiGrid(kids, d); // cartes à glisser : téléphone et tablette seulement (demande de Denis)
    app.innerHTML = soiHead(d.surprise ? `Surprise : ${mood.t}` : mood.t, `<a class="soi-count" href="#/soiree/${kids ? "kids" : "tous"}/coeurs" aria-label="Tes coups de cœur">${SOI_I.yes}<b id="soiN">${soiLikes(kids).length}</b></a>`)
      + `<div class="soi-play"><div class="soi-deck" id="soiDeck" aria-live="polite"><div class="soi-state"><i class="soi-spin"></i>Recherche des films…</div></div>
        <div class="soi-act" id="soiAct"><button class="soi-b" data-a="undo" aria-label="Revenir au film précédent">${SOI_I.undo}</button>
          <button class="soi-b no" data-a="no" aria-label="Passer ce film">${SOI_I.no}</button><button class="soi-b yes" data-a="yes" aria-label="J'aime ce film">${SOI_I.yes}</button>
          <button class="soi-b" data-a="info" aria-label="Voir la fiche">${SOI_I.info}</button></div>
        </div>`;
    const deck = $("#soiDeck"), act = $("#soiAct"), alive = () => deck.isConnected;
    const calm = matchMedia("(prefers-reduced-motion: reduce)").matches;
    let loading = null, failed = false, flying = false;

    const body = (it) => {
      const o = it.o, m = tpreview(o, "movie"), x = it.x;
      const facts = [m.imdbRating ? "★ " + m.imdbRating : "", x && x.runtime ? fmtMin(x.runtime) : "", m.releaseInfo || ""].filter(Boolean).join(" · ");
      return `<div class="soi-pic"><img src="${esc(timg(o.poster_path, "w780"))}" alt="" draggable="false" decoding="async" onerror="this.remove()"></div>
        <span class="soi-stamp yes" aria-hidden="true">J'aime</span><span class="soi-stamp no" aria-hidden="true">Je passe</span>
        <div class="soi-txt">${it.why ? `<span class="soi-why">${SOI_I.yes}Parce que tu as aimé ${esc(it.why.name)}</span>` : ""}
          <h2>${esc(m.name)}</h2><p class="soi-facts">${esc(facts)}</p><p class="soi-gen">${m.genres.slice(0, 3).map(genreLabel).map(esc).join(" · ")}</p>
          <p class="soi-ov">${esc(m.description || "")}</p>
          <button class="soi-tr" data-tr>${ICON.play}<span>Bande-annonce</span></button></div>`;
    };
    /** Les deux cartes visibles : celle du dessus (à glisser) et la suivante, déjà prête dessous. */
    const draw = () => {
      if (!alive()) return;
      flying = false;
      const top = d.queue[0];
      act.querySelectorAll(".no, .yes, [data-a=info]").forEach((b) => (b.disabled = !top));
      act.querySelector("[data-a=undo]").disabled = !d.back.length;
      $("#soiN").textContent = soiLikes(kids).length;
      if (top) {
        deck.innerHTML = [d.queue[1], top].map((it, i, a) => (it ? `<article class="soi-c ${i === a.length - 1 ? "top" : "under"}" ${i === a.length - 1 ? `aria-label="${esc(it.o.title || "")}"` : 'aria-hidden="true" inert'}>${body(it)}</article>` : "")).join("");
        drag(deck.querySelector(".soi-c.top"), top);
        d.queue.slice(0, 3).forEach((it) => { if (!it.x) tget("/movie/" + it.o.id).then((x) => { it.x = x; const p = alive() && d.queue[0] === it && deck.querySelector(".top .soi-facts"); if (p && x.runtime) p.textContent = [rating(it.o.vote_average) ? "★ " + rating(it.o.vote_average) : "", fmtMin(x.runtime), String(it.o.release_date || "").slice(0, 4)].filter(Boolean).join(" · "); }).catch(() => {}); });
      } else if (failed) state("Recherche impossible. Vérifie ta connexion.", [["Réessayer", more]]);
      else if (d.done) state(d.back.length || soiPass(kids).length ? "Tu as vu tous les films de cette envie." : "Aucun film pour ce choix. Essaie une durée plus longue ou une autre envie.",
        [...(soiPass(kids).length ? [["Revoir les films passés", again]] : []), ["Choisir une autre envie", () => history.back()]]);
      else state('<i class="soi-spin"></i>Recherche des films…', []);
      if (d.queue.length < 5 && !d.done && !failed) more();
    };
    const state = (html, btns) => { deck.innerHTML = `<div class="soi-state">${html}${btns.map(([l], i) => `<button class="btn ${i ? "" : "primary"}" data-i="${i}">${esc(l)}</button>`).join("")}</div>`;
      deck.querySelectorAll("[data-i]").forEach((b) => b.addEventListener("click", btns[b.dataset.i][1])); };
    const again = () => { soiSetPass(kids, []); SOI_DECKS.delete(key); soiDeck(kids, mood); };
    const more = () => {
      if (loading) return; failed = false;
      loading = soiLoad(d).catch(() => { failed = true; }).then(() => { loading = null; if (alive() && !deck.querySelector(".soi-c.top")) draw(); else if (alive() && d.queue[1] && !deck.querySelector(".soi-c.under") && !flying && !deck.querySelector(".soi-vid")) draw(); });
      if (!d.queue.length) state('<i class="soi-spin"></i>Recherche des films…', []);
    };
    const card = () => deck.querySelector(".soi-c.top");
    /** Film aimé ou passé : la carte part, la suivante est déjà là. */
    const decide = (yes, from = 0, speed = 0) => {
      const it = d.queue[0], el = card(); if (!it || !el || flying) return;
      flying = true;
      d.queue.shift(); d.back.push({ it, yes }); if (d.back.length > 20) d.back.shift();
      if (yes) {
        soiSetLikes(kids, [{ id: it.o.id, name: it.o.title || "", poster: timg(it.o.poster_path, "w342") }, ...soiLikes(kids).filter((x) => x.id !== it.o.id)]);
        soiSimilar({ id: it.o.id }, mood, kids).then((l) => { // les films proches passent devant, un sur deux
          if (!d.back.some((b) => b.it === it && b.yes)) return;
          const fresh = l.filter((o) => { const q = d.queue.findIndex((y, i) => i > 0 && y.o.id === o.id && !y.why); if (q > 0) { d.queue.splice(q, 1); return true; } return !d.seen.has(o.id); }).slice(0, 4);
          fresh.forEach((o, i) => { d.seen.add(o.id); d.queue.splice(Math.min(1 + i * 2, d.queue.length), 0, { o, why: { id: it.o.id, name: it.o.title || "" } }); });
          if (fresh.length && alive() && !flying && !deck.querySelector(".soi-vid") && !deck.querySelector(".dragging")) draw();
        }).catch(() => {});
      } else soiSetPass(kids, [it.o.id, ...soiPass(kids).filter((x) => x !== it.o.id)]);
      const w = (window.innerWidth + el.offsetWidth) / 2 + 60;
      if (calm) { el.style.transition = "opacity .15s"; el.style.opacity = "0"; return void setTimeout(draw, 150); }
      const ms = Math.max(160, Math.min(300, speed > 0.4 ? (w - Math.abs(from)) / speed : 300));
      el.classList.remove("dragging"); el.classList.add(yes ? "say-yes" : "say-no");
      el.style.transition = `transform ${ms}ms cubic-bezier(.3,.6,.4,1)`;
      el.style.transform = `translate3d(${yes ? w : -w}px, 0, 0) rotate(${yes ? 14 : -14}deg)`;
      setTimeout(draw, ms);
    };
    const undo = () => {
      const b = d.back.pop(); if (!b || flying) return;
      if (b.yes) { soiSetLikes(kids, soiLikes(kids).filter((x) => x.id !== b.it.o.id)); d.queue = d.queue.filter((x) => !x.why || x.why.id !== b.it.o.id); }
      else soiSetPass(kids, soiPass(kids).filter((x) => x !== b.it.o.id));
      d.queue.unshift(b.it); draw();
    };
    /** Le geste : la carte suit le doigt, puis part (distance ou élan) ou revient. */
    function drag(el, it) {
      let id = null, x0 = 0, y0 = 0, dx = 0, on = false, lx = 0, lt = 0, vel = 0, moved = false;
      el.addEventListener("dragstart", (e) => e.preventDefault());
      el.addEventListener("pointerdown", (e) => { if (flying || id != null || (e.pointerType === "mouse" && e.button) || e.target.closest("button, iframe")) return;
        id = e.pointerId; x0 = lx = e.clientX; y0 = e.clientY; lt = performance.now(); dx = vel = 0; on = moved = false; });
      el.addEventListener("pointermove", (e) => {
        if (e.pointerId !== id) return;
        const mx = e.clientX - x0, my = e.clientY - y0;
        if (!on) { if (Math.abs(mx) < 8 && Math.abs(my) < 8) return; if (Math.abs(my) > Math.abs(mx)) { id = null; return; } on = moved = true; x0 = e.clientX; el.classList.add("dragging"); el.style.transition = "none"; try { el.setPointerCapture(id); } catch (_) { /* */ } return; }
        dx = mx; const now = performance.now(); if (now > lt) vel = 0.7 * vel + 0.3 * ((e.clientX - lx) / (now - lt)); lx = e.clientX; lt = now;
        el.style.transform = `translate3d(${dx}px, 0, 0) rotate(${dx / 24}deg)`;
        el.style.setProperty("--yes", String(Math.min(1, Math.max(0, dx / 90)))); el.style.setProperty("--no", String(Math.min(1, Math.max(0, -dx / 90))));
      });
      const end = (e) => {
        if (e.pointerId !== id) return; id = null; if (!on) return; on = false;
        const far = Math.min(130, el.offsetWidth * 0.3), v = performance.now() - lt > 80 ? 0 : vel;
        if (e.type === "pointerup" && (Math.abs(dx) > far || (Math.abs(v) > 0.45 && Math.sign(v) === Math.sign(dx) && Math.abs(dx) > 24))) return decide(dx > 0, dx, Math.abs(v));
        el.classList.remove("dragging"); el.style.transition = "transform .3s cubic-bezier(.32,.72,0,1)"; el.style.transform = ""; el.style.setProperty("--yes", "0"); el.style.setProperty("--no", "0");
      };
      el.addEventListener("pointerup", end); el.addEventListener("pointercancel", end);
      el.addEventListener("click", (e) => {
        if (moved) { moved = false; return; }
        if (e.target.closest("[data-tr]")) return trailer(el, it);
        if (e.target.closest("[data-notr]")) { el.querySelector(".soi-vid").remove(); el.classList.remove("watch"); }
      });
    }
    /** La bande-annonce se lit dans la carte ; on peut toujours choisir avec les boutons ou en glissant le texte. */
    async function trailer(el, it) {
      const b = el.querySelector("[data-tr]"), t = b.querySelector("span"); if (b.disabled) return;
      b.disabled = true; t.textContent = "Chargement…";
      const m = { ...tpreview(it.o, "movie"), tmdbId: it.o.id, tmdbKind: "movie" };
      const v = await trailerVF(m).catch(() => null);
      if (!el.isConnected || d.queue[0] !== it) return;
      if (!v) { t.textContent = "Pas de bande-annonce en français"; return; }
      b.disabled = false; t.textContent = "Bande-annonce";
      const src = v.key.startsWith("dm:") ? "https://www.dailymotion.com/embed/video/" + encodeURIComponent(v.key.slice(3)) + "?autoplay=1" : ytSrc(v.key);
      el.querySelector(".soi-pic").insertAdjacentHTML("afterend", `<div class="soi-vid"><iframe src="${esc(src)}" title="Bande-annonce" allow="autoplay; encrypted-media; picture-in-picture; fullscreen" allowfullscreen referrerpolicy="strict-origin-when-cross-origin"></iframe>
        <button class="soi-tr" data-notr>${ICON.close}<span>Fermer la bande-annonce</span></button></div>`);
      el.classList.add("watch");
    }
    act.addEventListener("click", (e) => { const b = e.target.closest("[data-a]"); if (!b || b.disabled) return; const a = b.dataset.a;
      if (a === "undo") undo(); else if (a === "info") go(`#/title/movie/${enc("tmdb:movie:" + d.queue[0].o.id)}`); else decide(a === "yes"); });
    const keys = (e) => {
      if (!alive()) return document.removeEventListener("keydown", keys);
      if (e.altKey || e.ctrlKey || e.metaKey || e.target.closest("input, textarea, select")) return;
      if (e.key === "ArrowRight" || e.key === "ArrowLeft") { e.preventDefault(); decide(e.key === "ArrowRight"); }
    };
    document.addEventListener("keydown", keys);
    draw();
  }

  /** Ordinateur : la présentation classique, une grille d'affiches qu'on peut renouveler. */
  function soiGrid(kids, d) {
    app.innerHTML = soiHead(d.surprise ? `Surprise : ${d.mood.t}` : d.mood.t) + `<div class="pad soi-page"><div class="soi-grid" id="soiAll"></div><div class="soi-state" id="soiMsg"></div></div>`;
    const all = $("#soiAll"), msg = $("#soiMsg"); d.shown = d.shown || [];
    const cards = (l) => l.map(({ o }) => { const m = tpreview(o, "movie"); return `<div class="soi-card">${posterHTML(m)}<b>${esc(m.name)}</b><span>${esc([m.imdbRating ? "★ " + m.imdbRating : "", m.releaseInfo].filter(Boolean).join(" · "))}</span></div>`; }).join("");
    all.innerHTML = cards(d.shown);
    const more = async () => {
      msg.innerHTML = '<i class="soi-spin"></i>Recherche des films…';
      let failed = false;
      try { while (d.queue.length < 18 && !d.done) await soiLoad(d); } catch { failed = true; }
      if (!all.isConnected) return;
      const l = d.queue.splice(0, 18); d.shown.push(...l); all.insertAdjacentHTML("beforeend", cards(l));
      msg.innerHTML = failed ? '<span>Recherche impossible. Vérifie ta connexion.</span><button class="btn primary">Réessayer</button>'
        : d.done && !d.queue.length ? (d.shown.length ? "Tu as vu tous les films de cette envie." : "Aucun film pour ce choix. Essaie une durée plus longue ou une autre envie.") : '<button class="btn primary">Voir d\'autres films</button>';
      const b = msg.querySelector("button"); if (b) b.addEventListener("click", more);
    };
    if (d.shown.length) { msg.innerHTML = '<button class="btn primary">Voir d\'autres films</button>'; msg.querySelector("button").addEventListener("click", more); } else more();
  }

  /** « Tes coups de cœur » : les films aimés, et des films qui leur ressemblent. */
  function soiHearts(kids) {
    app.innerHTML = soiHead("Tes coups de cœur") + `<div class="pad soi-page"><div id="soiMine"></div><div id="soiIdeas"></div></div>`;
    const mine = $("#soiMine"), ideas = $("#soiIdeas"); let run = 0;
    const cardOf = (m, x = "") => `<div class="soi-card">${posterHTML(m)}${x}<b>${esc(m.name)}</b></div>`;
    const draw = async () => {
      const likes = soiLikes(kids), me = ++run;
      if (!likes.length) { ideas.innerHTML = ""; mine.innerHTML = `<div class="empty">Aucun coup de cœur pour l'instant.<br>Dans « Quoi regarder ? », glisse un film à droite pour l'ajouter ici.</div>`; return; }
      mine.innerHTML = `<div class="soi-grid">${likes.map((l) => cardOf({ id: "tmdb:movie:" + l.id, type: "movie", name: l.name, poster: l.poster },
        `<button class="soi-rm" data-rm="${esc(l.id)}" aria-label="Retirer ${esc(l.name)}">${SOI_I.no}</button>`)).join("")}</div>`;
      ideas.innerHTML = `<h2 class="soi-h">Dans le même esprit</h2><div class="soi-state"><i class="soi-spin"></i>Recherche des films…</div>`;
      const lists = await Promise.all(likes.slice(0, 6).map((l) => soiSimilar(l, null, kids).catch(() => [])));
      if (me !== run || !ideas.isConnected) return;
      const no = new Set([...likes.map((x) => x.id), ...soiPass(kids)]), out = [];
      for (let i = 0; i < 20 && out.length < 18; i++) lists.forEach((l) => { const o = l[i]; if (o && !no.has(o.id) && out.length < 18) { no.add(o.id); out.push(o); } });
      ideas.innerHTML = out.length ? `<h2 class="soi-h">Dans le même esprit</h2><div class="soi-grid">${out.map((o) => cardOf(tpreview(o, "movie"))).join("")}</div>` : "";
    };
    mine.addEventListener("click", (e) => { const b = e.target.closest("[data-rm]"); if (!b) return; e.stopPropagation(); soiSetLikes(kids, soiLikes(kids).filter((x) => String(x.id) !== b.dataset.rm)); draw(); });
    draw();
  }

  let exoBusy = false; // un seul lecteur natif à la fois (évite 2 écrans empilés sur double appui)
  async function openExo(ctx) {
    if (exoBusy) return;
    exoBusy = true;
    try { await openExo1(ctx); } finally { exoBusy = false; }
  }
  async function openExo1(ctx) {
    const { m, s, v } = ctx;
    const t = m.type === "series" && v ? `${m.name} · S${v.season}E${v.episode}${v.title ? " · " + v.title : ""}` : m.name;
    const subs = (ctx.subs || []).filter((x) => x && x.url).map((x) => ({ url: x.url, lang: x.lang || "", label: (LANG[String(x.lang || "").toLowerCase()] || x.lang || "Sous-titres") }));
    let r;
    try { r = await Capacitor.Plugins.TvoExo.open({ url: s.url, headers: s.headers || {}, title: t, start: ctx.start || 0, subs }); }
    catch (e) { toast("Lecture impossible : " + (e.message || e), 4000); return; }
    if (r && r.duration > 0) saveProgress({ videoId: ctx.videoId, metaId: m.id, type: m.type, name: m.name, poster: m.poster, background: m.background,
      season: v ? v.season : null, episode: v ? v.episode : null, episodeTitle: v ? v.title : null,
      position: Math.round(r.position * 1000), duration: Math.round(r.duration * 1000), updatedAt: Date.now() });
    if (DLP()) setTimeout(() => dlSmart(), 800);
    // Coupure dans le lecteur du téléphone : même reprise automatique
    if (r && r.error) {
      const R = ctx.rec || (ctx.rec = { n: 0, started: false }); if (r.position > 5) R.started = true; if (r.position - (ctx.start || 0) > 60) { R.n = 0; R.tried = []; }
      const s2 = await recoverSource(ctx).catch(() => null);
      if (s2) return openExo1({ ...ctx, s: s2, start: r.position > 5 ? r.position : ctx.start });
      toast("La source ne répond pas. Choisis une autre source.", 4000);
    }
    if (r && r.ended && m.type === "series") playNext(ctx);
    else if (typeof route === "function") route();
  }
  /** Lien web uniquement : vérifie si un lecteur intégré (réemballage MKV dans le navigateur) pourrait lire cette source.
   *  Lit seulement les 256 premiers Ko : droit de téléchargement (CORS), lecture par morceaux, codecs. Ne change rien d'autre. */
  const WEB_RELAY = "https://tvo-relais.tvo-relais-dn.workers.dev";
  async function webDiag(s, el) {
    const box = document.createElement("div"); box.className = "err";
    box.innerHTML = `<div class="card"><b style="font-size:20px">Test de compatibilité</b><div class="muted small" id="dgOut">Test en cours…</div>
      <button class="btn primary" id="dgCopy">Copier le résultat</button><button class="btn" id="dgClose">Fermer</button></div>`;
    el.appendChild(box);
    const out = box.querySelector("#dgOut"), L = [];
    const put = (ok, t) => { L.push((ok === null ? "• " : ok ? "✓ " : "✗ ") + t); out.innerHTML = L.map(esc).join("<br>"); };
    box.querySelector("#dgClose").addEventListener("click", () => box.remove());
    box.querySelector("#dgCopy").addEventListener("click", async () => { try { await navigator.clipboard.writeText(L.join("\n")); toast("Résultat copié ✓"); } catch { toast("Copie impossible"); } });
    put(null, "Navigateur : " + BROWSER + (isIOS ? " (iPhone/iPad)" : ""));
    const MS = window.ManagedMediaSource || window.MediaSource;
    put(!!MS, "Lecture par morceaux (MediaSource) : " + (window.ManagedMediaSource ? "oui (Managed)" : window.MediaSource ? "oui" : "non"));
    const sup = (c) => { try { return !!MS && MS.isTypeSupported(c); } catch { return false; } };
    put(sup('video/mp4; codecs="avc1.640028"'), "Image H.264");
    put(sup('video/mp4; codecs="hvc1.1.6.L120.90"'), "Image HEVC");
    put(sup('audio/mp4; codecs="mp4a.40.2"'), "Son AAC");
    put(sup('audio/mp4; codecs="ac-3"'), "Son Dolby AC3");
    put(sup('audio/mp4; codecs="ec-3"'), "Son Dolby E-AC3 / Atmos");
    let r;
    try { r = await fetch(s.url, { headers: { Range: "bytes=0-262143" }, mode: "cors", redirect: "follow" }); }
    catch (e) {
      put(false, "Téléchargement direct refusé (CORS) : essai par le relais TVO…");
      try { r = await fetch(WEB_RELAY + "/?u=" + encodeURIComponent(s.url), { headers: { Range: "bytes=0-262143" }, mode: "cors" }); put(r.ok, "Relais TVO : " + (r.ok ? "répond" : "erreur " + r.status)); }
      catch { put(false, "Relais TVO injoignable"); return; }
      if (!r.ok) return;
    }
    let host = ""; try { host = new URL(r.url).host; } catch { /* */ }
    put(r.ok, `Téléchargement direct autorisé (${r.status}) · serveur ${host}`);
    put(r.status === 206, r.status === 206 ? "Lecture par morceaux acceptée (avance rapide possible)" : "Le serveur renvoie tout le fichier d'un coup (avance rapide difficile)");
    const len = (r.headers.get("content-range") || "").split("/")[1] || r.headers.get("content-length");
    if (len) put(null, "Taille : " + (Number(len) / 1e9).toFixed(2) + " Go");
    let b;
    try { const rd = r.body.getReader(), parts = []; let n = 0;
      while (n < 262144) { const { done, value } = await rd.read(); if (done) break; parts.push(value); n += value.length; }
      try { rd.cancel(); } catch { /* */ }
      b = new Uint8Array(n); let o = 0; parts.forEach((p) => { b.set(p.subarray(0, Math.min(p.length, n - o)), o); o += p.length; });
    } catch { put(false, "Lecture du début du fichier impossible"); return; }
    const mkv = b[0] === 0x1a && b[1] === 0x45 && b[2] === 0xdf && b[3] === 0xa3;
    const mp4 = String.fromCharCode(...b.subarray(4, 8)) === "ftyp";
    put(null, "Emballage : " + (mkv ? "MKV" : mp4 ? "MP4" : "autre"));
    const txt = new TextDecoder("latin1").decode(b);
    const codecs = ["V_MPEG4/ISO/AVC", "V_MPEGH/ISO/HEVC", "V_AV1", "A_AAC", "A_AC3", "A_EAC3", "A_DTS", "A_TRUEHD", "A_OPUS", "S_TEXT/UTF8", "S_TEXT/ASS", "S_HDMV/PGS"].filter((c) => txt.includes(c));
    if (mkv) put(codecs.length > 0, "Pistes trouvées : " + (codecs.join(", ") || "aucune dans le début du fichier"));
    const audioOk = codecs.some((c) => (c === "A_AAC" && sup('audio/mp4; codecs="mp4a.40.2"')) || (c === "A_AC3" && sup('audio/mp4; codecs="ac-3"')) || (c === "A_EAC3" && sup('audio/mp4; codecs="ec-3"')));
    const videoOk = codecs.some((c) => (c === "V_MPEG4/ISO/AVC" && sup('video/mp4; codecs="avc1.640028"')) || (c === "V_MPEGH/ISO/HEVC" && sup('video/mp4; codecs="hvc1.1.6.L120.90"')));
    if (mkv) { const seek = r.status === 206; put(videoOk && audioOk && seek, !(videoOk && audioOk) ? "VERDICT : pas lisible ici même avec un lecteur intégré (" + (!videoOk ? "image" : "son") + " non pris en charge)" : seek ? "VERDICT : un lecteur intégré pourrait lire cette source ici" : "VERDICT : pas de lecteur intégré possible sur cette source (le serveur ne découpe pas le fichier)"); }
  }
  function openPlayer(ctx) {
    if (EXO() && ctx.m.type !== "tv" && !ctx.forceNative) { const el = $("#player"); if (el) el._save = null; return openExo(ctx); }
    const { m, s, v } = ctx;
    const el = $("#player");
    el.hidden = false; document.body.style.overflow = "hidden"; el.classList.add("nv2"); el.classList.toggle("is-series", m.type === "series");
    const PAUSE = '<svg viewBox="0 0 24 24" fill="currentColor"><rect x="6" y="4" width="4" height="16" rx="1"/><rect x="14" y="4" width="4" height="16" rx="1"/></svg>';
    const R10 = (dir) => `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" style="${dir > 0 ? "transform:scaleX(-1)" : ""}"><path d="M4 12a8 8 0 1 0 3-6.2"/><path d="M4 3v4h4"/></svg>`;
    el.innerHTML = `
      <video id="vid" playsinline autoplay preload="auto"></video>
      <div class="ploading" id="pLoad"><span></span></div>
      <div class="nf" id="nf">
        <div class="nf-top">
          <div class="pl-clock" id="pClock"><b id="pNow"></b><span id="pEnd"></span></div>
          <b class="nf-spd" id="pSpd" hidden></b>
          ${document.pictureInPictureEnabled || isIOS || window.TvoPip ? `<button class="nf-ic" id="pPip" aria-label="Image dans l'image"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="5" width="18" height="14" rx="2"/><rect x="12" y="11" width="7" height="6" rx="1" fill="currentColor"/></svg></button>` : ""}
          <button class="nf-ic" id="pLock" aria-label="Verrouiller les commandes"><svg viewBox="0 0 24 24" fill="currentColor"><path class="lk-on" d="M17 9h-1V7a4 4 0 0 0-8 0v2H7a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-8a2 2 0 0 0-2-2zm-7-2a2 2 0 0 1 4 0v2h-4zm2 9.5a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3z"/></svg></button>
          <button class="nf-ic" id="pClose" aria-label="Fermer"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M20 12H5M11 5l-7 7 7 7"/></svg></button>
        </div>
        <div class="nf-mid">
          <button class="nf-big" id="pBack" aria-label="Reculer de 10 secondes">${R10(-1)}<i>10</i></button>
          <button class="nf-play" id="pPlay" aria-label="Lecture / pause">${PAUSE}</button>
          <button class="nf-big" id="pFwd" aria-label="Avancer de 10 secondes">${R10(1)}<i>10</i></button>
        </div>
        <div class="nf-bot">
          <div class="nf-title"><b>${esc(m.name)}</b><span>${v && v.season != null ? `S${v.season} E${v.episode} • ${esc(v.title)}` : esc(s.addonName)}</span></div>
          <div class="nf-seek"><input type="range" id="pSeek" min="0" max="1000" value="0" aria-label="Position"></div>
          <div class="nf-row nv2-row">
            ${m.type === "series" ? `<button class="nf-ico" id="pNext" aria-label="Épisode suivant"><svg viewBox="0 0 24 24" fill="currentColor"><path d="M5 4.5v15l11-7.5z"/><rect x="17.5" y="4.5" width="2.5" height="15" rx="1"/></svg></button>` : ""}
            <button class="nf-ico" id="pSubs" aria-label="Sous-titres"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="2.5" y="5" width="19" height="14" rx="4"/><path d="M10.4 10.3a2.1 2.1 0 1 0 0 3.4M17.2 10.3a2.1 2.1 0 1 0 0 3.4"/></svg></button>
            <button class="nf-ico" id="pAudio" aria-label="Pistes audio"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="6" y="2.5" width="12" height="19" rx="3"/><circle cx="12" cy="8" r="1.6"/><circle cx="12" cy="15" r="3"/></svg></button>
            <button class="nf-ico" id="pSrcs" aria-label="Changer de source"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M7 18h10.5a4 4 0 0 0 .6-7.95A6 6 0 0 0 6.6 9.1 4.5 4.5 0 0 0 7 18z"/></svg></button>
            ${m.type === "series" ? `<button class="nf-ico" id="pEps" aria-label="Épisodes"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="8" width="13" height="12" rx="2"/><path d="M7 5h12a2 2 0 0 1 2 2v9"/></svg></button>` : ""}
            <button class="nf-ico" id="pMore" aria-label="Plus d'options"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 5l7 7-7 7"/></svg></button>
            <span class="nf-time" id="pTime">0:00</span>
          </div>
          <div class="nf-more" id="pMoreBox" hidden>
            ${m.type === "series" ? `<button class="nf-opt" id="pPrev"><svg viewBox="0 0 24 24" fill="currentColor"><path d="M19 4v16L8 12zM5 4h2v16H5z"/></svg><span>Épisode précédent</span></button>` : ""}
            <button class="nf-opt" id="pSpeed"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M12 14l4-5"/><path d="M3.5 17a9 9 0 1 1 17 0"/></svg><span>Vitesse (x1)</span></button>
            <button class="nf-opt" id="pFit"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5"/></svg><span>Ajuster</span></button>
          </div>
        </div>
      </div>
      <div class="nf-sheet" id="pSheet" hidden></div>
      <div class="pflash" id="pFlash" hidden></div>`;
    // iPhone : si le format est lisible par Safari (MP4, HLS…), on utilise le lecteur Safari → image dans l'image possible.
    // Sinon (MKV, DTS, en-têtes…) : moteur MPV. Si Safari échoue, on bascule tout seul sur MPV.
    const safariOk = (x) => !!x && !x.needsHeaders && !(x.headers && Object.keys(x.headers).length) && /\.(mp4|m4v|mov|m3u8)(\?|$)/i.test(x.url || "")
      && !/\bmkv\b|\bremux\b|\bdts\b|dts-hd|truehd|\bavi\b/i.test(`${x.name || ""} ${x.title || ""}`);
    // Titre et affiche pour l'écran verrouillé de l'iPhone (lecteur MPV)
    window.TVO_NOW = { title: m.type === "series" && ctx.v ? `${m.name} · S${ctx.v.season}E${ctx.v.episode}` : (m.name || "TVO"), poster: m.poster || "" };
    const useMpv = MPV() && m.type !== "tv" && !ctx.forceNative && (ANDROID_APP() || ctx.forceMpv || !LS.get("pip_auto", true) || !safariOk(s));
    if (useMpv) { $("#vid").remove(); mpvVid = new MpvVideo(); document.documentElement.classList.add("mpv-on"); }
    const video = useMpv ? mpvVid : $("#vid");
    const fmt = (t) => { if (!isFinite(t)) return m.type === "tv" ? "En direct" : ""; t = Math.max(0, Math.floor(t)); const h = Math.floor(t / 3600), mm = Math.floor((t % 3600) / 60), ss = t % 60; return (h ? h + ":" + String(mm).padStart(2, "0") : mm) + ":" + String(ss).padStart(2, "0"); };
    $("#pClose").addEventListener("click", closePlayer);
    const flash = (t) => { const f = $("#pFlash"); f.textContent = t; f.hidden = false; clearTimeout(flash._t); flash._t = setTimeout(() => (f.hidden = true), 800); };
    const seek = (d) => { if (!isFinite(video.duration)) return; video.currentTime = Math.max(0, Math.min(video.duration - 1, video.currentTime + d)); flash((d > 0 ? "+" : "−") + Math.abs(d) + " s"); };
    $("#pBack").addEventListener("click", (e) => { e.stopPropagation(); seek(-10); wake(); });
    $("#pFwd").addEventListener("click", (e) => { e.stopPropagation(); seek(10); wake(); });
    const playBtn = $("#pPlay");
    playBtn.addEventListener("click", (e) => { e.stopPropagation(); video.paused ? video.play() : video.pause(); });
    video.addEventListener("play", () => (playBtn.innerHTML = PAUSE));
    video.addEventListener("pause", () => (playBtn.innerHTML = ICON.play));
    const seekEl = $("#pSeek"), timeEl = $("#pTime"); let dragging = false;
    seekEl.addEventListener("input", () => { dragging = true; if (isFinite(video.duration)) timeEl.textContent = fmt(video.duration * seekEl.value / 1000) + " / " + fmt(video.duration); wake(); });
    seekEl.addEventListener("change", () => { if (isFinite(video.duration)) video.currentTime = video.duration * seekEl.value / 1000; dragging = false; });
    // Doigt posé ou glissé n'importe où sur la barre (zone haute et large) : sur iPhone, le curseur natif ne réagit
    // qu'en attrapant exactement la petite boule, et un simple appui sur la barre ne fait rien.
    const seekZone = seekEl.parentElement;
    const seekAt = (x) => { const r = seekEl.getBoundingClientRect(); const f = Math.min(1, Math.max(0, (x - r.left) / r.width));
      seekEl.value = String(Math.round(f * 1000)); seekEl.style.setProperty("--p", f * 100 + "%");
      if (isFinite(video.duration)) timeEl.textContent = fmt(video.duration * f) + " / " + fmt(video.duration); };
    seekZone.addEventListener("pointerdown", (e) => {
      if (seekEl.disabled || !isFinite(video.duration) || !(video.duration > 0)) return;
      e.preventDefault(); e.stopPropagation(); dragging = true; wake();
      try { seekZone.setPointerCapture(e.pointerId); } catch { /* */ }
      seekAt(e.clientX);
    });
    seekZone.addEventListener("pointermove", (e) => { if (!dragging) return; e.preventDefault(); seekAt(e.clientX); wake(); });
    const seekEnd = (e) => { if (!dragging) return; dragging = false;
      if (isFinite(video.duration)) video.currentTime = video.duration * seekEl.value / 1000; e.stopPropagation(); };
    seekZone.addEventListener("pointerup", seekEnd); seekZone.addEventListener("pointercancel", seekEnd);
    seekZone.addEventListener("click", (e) => e.stopPropagation());
    video.addEventListener("timeupdate", () => {
      if (dragging) return;
      if (isFinite(video.duration) && video.duration > 0) { seekEl.disabled = false; seekEl.value = String(Math.round(video.currentTime / video.duration * 1000)); timeEl.textContent = fmt(video.currentTime) + " / " + fmt(video.duration); seekEl.style.setProperty("--p", (video.currentTime / video.duration * 100) + "%"); }
      else { timeEl.textContent = m.type === "tv" ? "● En direct" : "Chargement…"; seekEl.disabled = true; }
    });
    // Heure actuelle et heure de fin (tient compte de la vitesse), en haut à droite, à la seconde près
    const hm = (d) => d.toLocaleTimeString("fr-FR", { hour: "2-digit", minute: "2-digit" });
    const tickClock = () => {
      if (!$("#pNow")) return clearInterval(clockT);
      const now = new Date(); $("#pNow").textContent = hm(now);
      // Durée fiable : celle du lecteur, sinon celle déjà connue (fichier téléchargé, reprise) ; on ignore les valeurs incohérentes
      const known = (S.prog.find((x) => x.videoId === ctx.videoId) || {}).duration / 1000;
      let dur = isFinite(video.duration) && video.duration > 0 ? video.duration : (known > 0 ? known : NaN);
      const cur = Math.max(0, video.currentTime || 0), rate = video.playbackRate > 0 ? video.playbackRate : 1;
      if (!(dur > 0) || dur > 12 * 3600 || cur > dur + 5) { $("#pEnd").textContent = ""; return; }
      const end = now.getTime() + Math.max(0, dur - cur) / rate * 1000;
      // Pas de clignotement : l'heure de fin ne bouge que si elle change vraiment (plus de 45 s), ou en pause
      if (!tickClock.end || Math.abs(end - tickClock.end) > 45000 || video.paused) tickClock.end = end;
      $("#pEnd").textContent = "Fin à " + hm(new Date(tickClock.end));
    };
    const clockT = setInterval(tickClock, 1000); tickClock();
    const speeds = [1, 1.25, 1.5, 2, 0.75];
    $("#pSpeed").addEventListener("click", (e) => { e.stopPropagation(); const i = (speeds.indexOf(video.playbackRate) + 1) % speeds.length; video.playbackRate = speeds[i]; e.currentTarget.querySelector("span").textContent = `Vitesse (x${speeds[i]})`; flash("Vitesse x" + speeds[i]); wake(); });
    $("#pFit").addEventListener("click", (e) => { e.stopPropagation(); const cover = video.style.objectFit !== "cover"; video.style.objectFit = cover ? "cover" : "contain"; e.currentTarget.querySelector("span").textContent = cover ? "Remplir" : "Ajuster"; wake(); });
    $("#pLock").addEventListener("click", (e) => { e.stopPropagation(); const on = el.classList.toggle("locked"); flash(on ? "Commandes verrouillées" : "Commandes déverrouillées"); wake(); });
    const pv = $("#pPrev"); if (pv) pv.addEventListener("click", (e) => { e.stopPropagation(); const i = m.episodes.findIndex((x) => x.id === ctx.videoId); if (i > 0) playEpisode(ctx, m.episodes[i - 1]); else toast("C'est le premier épisode"); });
    const pe = $("#pEps"); if (pe) pe.addEventListener("click", (e) => { e.stopPropagation(); episodesSheet(ctx); });
    $("#pSpeed").addEventListener("click", () => { const r = video.playbackRate, b = $("#pSpd"); if (b) { b.hidden = r === 1; b.textContent = r + "x"; } });
    $("#pMore").addEventListener("click", (e) => { e.stopPropagation(); const box = $("#pMoreBox"); box.hidden = !box.hidden; e.currentTarget.classList.toggle("on", !box.hidden); wake(); });
    $("#pAudio").addEventListener("click", (e) => { e.stopPropagation(); drawTracks("audio"); });
    $("#pSrcs").addEventListener("click", (e) => { e.stopPropagation(); sourcesSheet(ctx, video.currentTime || 0); });
    const nx = $("#pNext"); if (nx) nx.addEventListener("click", (e) => { e.stopPropagation(); playNext(ctx); });
    // Feuille audio + sous-titres : langues claires (français d'abord), taille, fond, décalage précis
    const subPref = LS.get("subpref", { size: 1, box: false });
    let subShift = 0;
    const applySubStyle = () => {
      el.style.setProperty("--sub-size", subPref.size);
      if (useMpv) video.P.setSubScale({ scale: subPref.size });
      el.classList.toggle("sub-box", !!subPref.box);
      el.style.setProperty("--sub-color", subPref.color || "#fff");
      el.dataset.subEdge = String(subPref.edge || 0);
      LS.set("subpref", subPref);
    };
    applySubStyle();
    const shiftCues = (d) => {
      subShift = Math.round((subShift + d) * 10) / 10;
      if (useMpv) { video.P.addSubDelay({ delta: d }); return; }
      [...video.textTracks].forEach((t) => { const c = t.cues; if (!c) return;
        for (let i = 0; i < c.length; i++) { c[i].startTime = Math.max(0, c[i].startTime + d); c[i].endTime = Math.max(0, c[i].endTime + d); } });
    };
    const langName = (code, label) => {
      const l = String(label || ""), c = String(code || "").trim().toLowerCase();
      const normalizedLabel = l.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
      // Les flux utilisent plusieurs codes ISO et parfois un libellé anglais (« French »).
      // Ils doivent tous être affichés comme « Français » et classés en premier.
      const isFrench = /^(fr|fre|fra)([-_]|$)/i.test(c) ||
        /\b(french|francais|vf(?:f|q|i|2)?|true[ ._-]?french)\b/i.test(normalizedLabel);
      const isEnglish = /^(en|eng)([-_]|$)/i.test(c) || /\b(english|anglais)\b/i.test(normalizedLabel);
      const variant = /\bvfq\b|queb|canad/.test(normalizedLabel) || /^fr[-_]ca/.test(c) ? " (Québec)" : /\bvff\b|true[ ._-]?french|\bfrance\b/.test(normalizedLabel) ? " (France)" : "";
      const base = isFrench ? "Français" + variant : LANG[c] || LANG[c.slice(0, 2)] || (l && l.length < 30 ? l : "") || "Inconnue";
      const tags = [];
      if (/forc/i.test(l)) tags.push("Forcés");
      if (/sdh|malentend|cc\b/i.test(l)) tags.push("Sourds et malentendants");
      if (/5\.1|6ch/i.test(l)) tags.push("5.1");
      if (/ad\b|audiodesc/i.test(l)) tags.push("Audiodescription");
      return { name: base, tags, rank: isFrench ? 0 : isEnglish ? 1 : 2 };
    };
    // Audio et sous-titres : même panneau latéral que Épisodes et Sources
    const drawTracks = (mode) => {
      const sh = $("#pSheet");
      const tt = [...video.textTracks];
      const at = video.audioTracks ? [...video.audioTracks] : [];
      const hlsAudio = hls ? hls.audioTracks : [];
      const audioItems = (hlsAudio.length > 1 ? hlsAudio.map((t, i) => [`ha${i}`, langName(t.lang, t.name), hls.audioTrack === i])
        : at.map((t, i) => [`a${i}`, langName(t.language, t.label), t.enabled])).sort((x, y) => x[1].rank - y[1].rank);
      // Pistes de même nom (ex. 2 × « Français 5.1 ») : on les numérote pour pouvoir les distinguer
      const number = (items) => { const id = (n) => n.name + n.tags.join(), seen = {}, tot = {}; items.forEach((x) => { tot[id(x[1])] = (tot[id(x[1])] || 0) + 1; });
        items.forEach((x) => { const k = id(x[1]); if (tot[k] > 1) { seen[k] = (seen[k] || 0) + 1; x[1] = { ...x[1], name: `${x[1].name} · piste ${seen[k]}` }; } }); };
      number(audioItems);
      const subItems = tt.map((t, i) => [`t${i}`, langName(t.language, t.label), t.mode === "showing"]).sort((x, y) => x[1].rank - y[1].rank || x[1].name.localeCompare(y[1].name, "fr"));
      number(subItems);
      const off = tt.every((t) => t.mode !== "showing");
      const row = ([k, n, on]) => `<button data-k="${k}" class="sd-opt${on ? " cur" : ""}"><span class="ck">${on ? "✓" : ""}</span><b>${esc(n.name)}</b>${n.tags.map((g) => `<i>${esc(g)}</i>`).join("")}</button>`;
      const tabs = `<div class="sd-seasons"><button class="${mode === "audio" ? "on" : ""}" data-tab="audio">Audio</button><button class="${mode === "subs" ? "on" : ""}" data-tab="subs">Sous-titres</button></div>`;
      const body = mode === "audio"
        ? (audioItems.length ? audioItems.map(row).join("") : '<div class="sd-note">Le navigateur ne donne accès qu’à une seule piste audio sur ce fichier. Choisis une source VFF/VF AAC pour le français.</div>')
        : `<button data-k="off" class="sd-opt${off ? " cur" : ""}"><span class="ck">${off ? "✓" : ""}</span><b>Désactivés</b></button>${subItems.map(row).join("")}
          <h3 class="sd-sub">Taille</h3><div class="sd-pills">${[["Petite", 0.8], ["Normale", 1], ["Grande", 1.25], ["Très grande", 1.5]].map(([l, k]) => `<button data-size="${k}" class="${subPref.size === k ? "on" : ""}">${l}</button>`).join("")}</div>
          <h3 class="sd-sub">Style</h3><div class="sd-pills"><button data-box="0" class="${!subPref.box ? "on" : ""}">Ombre</button><button data-box="1" class="${subPref.box ? "on" : ""}">Fond noir</button></div>
          <h3 class="sd-sub">Décalage</h3><div class="sd-pills sd-shift"><button data-sh="-0.5">−0,5 s</button><button data-sh="-0.1">−0,1 s</button><b>${subShift > 0 ? "+" : ""}${subShift.toFixed(1).replace(".", ",")} s</b><button data-sh="0.1">+0,1 s</button><button data-sh="0.5">+0,5 s</button></div>
          <div class="sd-note">En arrière si les sous-titres arrivent trop tard, en avant s'ils arrivent trop tôt.</div>`;
      sh.innerHTML = `<div class="sd-head"><h2>${mode === "audio" ? "Audio" : "Sous-titres"}</h2><button class="sd-close" id="shClose">Fermer</button></div>${tabs}<div class="sd-list">${body}</div>`;
      sh.hidden = false; sh.className = "nf-sheet nv2-side";
      sh.querySelectorAll("[data-tab]").forEach((b) => b.addEventListener("click", (ev) => { ev.stopPropagation(); drawTracks(b.dataset.tab); }));
      sh.querySelectorAll("[data-k]").forEach((b) => b.addEventListener("click", (ev) => {
        ev.stopPropagation(); const k = b.dataset.k;
        if (k === "off") tt.forEach((t) => (t.mode = "disabled"));
        else if (k[0] === "t") tt.forEach((t, i) => (t.mode = "t" + i === k ? "showing" : "disabled"));
        else if (k.startsWith("ha")) hls.audioTrack = Number(k.slice(2));
        else if (k[0] === "a") at.forEach((t, i) => (t.enabled = "a" + i === k));
        drawTracks(mode);
      }));
      sh.querySelectorAll("[data-size]").forEach((b) => b.addEventListener("click", (ev) => { ev.stopPropagation(); subPref.size = Number(b.dataset.size); applySubStyle(); drawTracks(mode); }));
      sh.querySelectorAll("[data-box]").forEach((b) => b.addEventListener("click", (ev) => { ev.stopPropagation(); subPref.box = b.dataset.box === "1"; applySubStyle(); drawTracks(mode); }));
      sh.querySelectorAll("[data-sh]").forEach((b) => b.addEventListener("click", (ev) => { ev.stopPropagation(); shiftCues(Number(b.dataset.sh)); drawTracks(mode); }));
      $("#shClose").addEventListener("click", (ev) => { ev.stopPropagation(); sh.hidden = true; });
      sh.onclick = (ev) => { if (ev.target === sh) sh.hidden = true; ev.stopPropagation(); };
    };
    $("#pSubs").addEventListener("click", (e) => { e.stopPropagation(); drawTracks("subs"); });
    const pip = $("#pPip");
    if (pip) pip.addEventListener("click", async (e) => {
      e.stopPropagation();
      if (window.TvoPip) { TvoPip.enter(); return; }
      // Lecteur MPV (MKV, HEVC…) : l'iPhone ne sait pas mettre ce lecteur en incrustation.
      // Si le format le permet, on repasse sur le lecteur de l'iPhone à la même seconde, puis un 2e appui lance l'incrustation.
      if (mpvVid) {
        // Lecteur MPV : incrustation native (les images de mpv sont transmises à iOS), puis repli sur l'ancien comportement
        const P = window.Capacitor && Capacitor.Plugins && Capacitor.Plugins.TvoMpv;
        if (P && P.pip) {
          try { await P.pip(); return; }
          catch (err) { if (!safariOk(s)) { toast((err && err.message) || "Image dans l'image indisponible pour cette vidéo", 4000); return; } }
        }
        if (safariOk(s)) { const t = mpvVid.currentTime || 0; closePlayer(); openPlayer({ ...ctx, forceNative: true, forceMpv: false, start: t > 2 ? t : ctx.start }); toast("Touche encore l'icône pour lancer l'image dans l'image", 4000); }
        else toast("Ce fichier (MKV, HEVC…) ne peut pas passer en image dans l'image sur iPhone. Choisis une source MP4 si tu en as besoin.", 5000);
        return;
      }
      try { if (video.webkitSetPresentationMode) video.webkitSetPresentationMode(video.webkitPresentationMode === "picture-in-picture" ? "inline" : "picture-in-picture");
        else if (document.pictureInPictureElement) await document.exitPictureInPicture(); else await video.requestPictureInPicture(); } catch { toast("Image dans l'image indisponible"); }
    });
    // Android : passage automatique en image dans l'image quand on quitte l'appli pendant la lecture
    if (window.TvoPip) {
      video.addEventListener("play", () => TvoPip.arm(true));
      ["pause", "ended"].forEach((ev) => video.addEventListener(ev, () => TvoPip.arm(false)));
      window.addEventListener("pagehide", () => TvoPip.arm(false));
    }
    // Chargement
    const load = $("#pLoad");
    ["waiting", "stalled", "loadstart"].forEach((ev) => video.addEventListener(ev, () => (load.hidden = false)));
    ["playing", "canplay", "pause"].forEach((ev) => video.addEventListener(ev, () => (load.hidden = true)));
    // Commandes qui apparaissent / disparaissent ; double appui à gauche / à droite = −10 s / +10 s
    let idle;
    const wake = () => { el.classList.remove("idle"); clearTimeout(idle); idle = setTimeout(() => !video.paused && $("#pSheet").hidden && el.classList.add("idle"), 3500); };
    let lastTap = 0, tapTimer;
    $("#nf").addEventListener("click", (e) => {
      if (e.target.closest("button, input")) return;
      const now = Date.now();
      if (now - lastTap < 300 && !el.classList.contains("locked")) { clearTimeout(tapTimer); seek(e.clientX < window.innerWidth / 2 ? -10 : 10); wake(); }
      else tapTimer = setTimeout(() => { if (el.classList.contains("idle")) wake(); else el.classList.add("idle"); }, 280);
      lastTap = now;
    });
    video.addEventListener("pause", wake); wake();

    // Sous-titres (convertis en WebVTT)
    if (!useMpv) ctx.subs.slice(0, 20).forEach(async (sub, i) => {
      try {
        const r = await fetch(sub.url); let txt = await r.text();
        if (!/^WEBVTT/.test(txt)) txt = srtToVtt(txt);
        const tr = document.createElement("track");
        tr.kind = "subtitles"; tr.label = LANG[(sub.lang || "").toLowerCase()] || sub.lang || "Sous-titres " + (i + 1);
        tr.srclang = (sub.lang || "und").slice(0, 2);
        tr.src = URL.createObjectURL(new Blob([txt], { type: "text/vtt" }));
        video.appendChild(tr);
      } catch { /* ignore */ }
    });

    const isHls = /\.m3u8(\?|$)/i.test(s.url);
    if (useMpv) {
      const subs = ctx.subs.slice(0, 20).map((x, i) => ({ url: x.url, lang: x.lang || "und", title: LANG[(x.lang || "").toLowerCase()] || x.lang || "Sous-titres " + (i + 1) }));
      video.start(s.url, ctx.start > 0 ? ctx.start : 0, s.headers || {}, subs).catch(() => fail("Lecteur MPV indisponible"));
    } else if (isHls && !isIOS && window.Hls && window.Hls.isSupported()) {
      // Films/séries : pas de mode « faible latence » (réservé au direct), tampon plus large ; 3 reprises max puis on propose une autre source
      hls = new window.Hls({ enableWorker: true, lowLatencyMode: m.type === "tv", backBufferLength: 60, maxBufferLength: 60 });
      hls.loadSource(s.url); hls.attachMedia(video);
      let hlsTries = 0;
      hls.on(window.Hls.Events.MANIFEST_PARSED, () => { try {
        const tracks = hls.audioTracks || [];
        if (tracks.length) saveAudioVerification(s.url, tracks.map((t) => ({ type: "audio", lang: t.lang, title: t.name })), window.TVO_AUDIO_CONTEXT);
        const isFrT = (t) => /^(fr|fre|fra)\\b/i.test(t.lang || "") || /fran|\\bvf|french|\\bfr\\b/i.test(t.name || "");
        const isQc = (t) => /vfq|quebec|canad|fr[-_]ca/i.test((t.lang || "") + " " + (t.name || ""));
        const ixA = tracks.findIndex((t) => isFrT(t) && !isQc(t)); const ix = ixA >= 0 ? ixA : tracks.findIndex(isFrT);
        if (tracks.length > 1 && ix >= 0) hls.audioTrack = ix;
      } catch { /* */ } });
      // Un segment bien reçu remet le compteur à zéro : quelques coupures isolées pendant un long film ne font plus échouer la lecture (la limite de 3 erreurs consécutives reste)
      hls.on(window.Hls.Events.FRAG_LOADED, () => { hlsTries = 0; });
      hls.on(window.Hls.Events.ERROR, (_, d) => { if (!d.fatal) return; if (++hlsTries > 3) return fail("La source ne répond plus");
        if (d.type === "networkError") hls.startLoad(); else if (d.type === "mediaError") hls.recoverMediaError(); else fail("Lecture impossible"); });
    } else {
      video.src = s.url;
    }
    if (!useMpv) video.addEventListener("loadedmetadata", () => { if (ctx.start > 0 && ctx.start < video.duration - 5) video.currentTime = ctx.start; }, { once: true });
    // Fichier à plusieurs langues : le français est choisi tout seul (sinon le lecteur prend souvent l'anglais)
    const isFr = (c, l) => /^(fr|fre|fra)\b/i.test(c || "") || /fran|\bvf|french|\bfr\b/i.test(l || "");
    const isQcT = (c, l) => /vfq|quebec|canad|fr[-_]ca/i.test((c || "") + " " + (l || ""));
    if (!useMpv) video.addEventListener("loadedmetadata", () => { try {
      const at = video.audioTracks ? [...video.audioTracks] : [];
      if (at.length) saveAudioVerification(s.url, at.map((t) => ({ type: "audio", lang: t.language, title: t.label })), window.TVO_AUDIO_CONTEXT);
      const iA = at.findIndex((t) => isFr(t.language, t.label) && !isQcT(t.language, t.label)); const i = iA >= 0 ? iA : at.findIndex((t) => isFr(t.language, t.label));
      if (at.length > 1 && i >= 0 && !at[i].enabled) at.forEach((t, k) => (t.enabled = k === i));
    } catch { /* */ } }, { once: true });


    // Reprise automatique : dernière position vraiment lue, compteur remis à zéro après 1 min de lecture normale
    const REC = ctx.rec || (ctx.rec = { n: 0, started: false });
    const alive = () => (useMpv ? video.alive : document.body.contains(video));
    let livePos = ctx.start || 0, seenPos = -1, okTicks = 0, stuck = 0;
    video.addEventListener("timeupdate", () => { if (video.currentTime > 1 && !video.ended && !video._ended) livePos = video.currentTime; });
    const beat = setInterval(() => {
      if (!alive()) return clearInterval(beat);
      if (failed || document.hidden || video.paused || m.type === "tv") { stuck = 0; return; }
      if (livePos !== seenPos) { if (seenPos >= 0) { REC.started = true; if (++okTicks >= 12) { REC.n = 0; REC.tried = []; } } stuck = 0; }
      else if (okTicks > 0 && ++stuck >= 5) { stuck = 0; fail("La vidéo s'est arrêtée"); } // image figée depuis 25 s
      seenPos = livePos;
    }, 5000);
    const restart = async (why) => {
      failed = true; const ld = $("#pLoad"); if (ld) ld.hidden = false; if (REC.started) toast("Connexion perdue, reprise…");
      const at = livePos > 1 ? livePos : ctx.start;
      const s2 = await recoverSource(ctx).catch(() => null);
      if (!alive()) return; // lecteur fermé entre-temps
      if (!s2) { failed = false; return fail(why, true); }
      closePlayer(); openPlayer({ ...ctx, s: s2, start: at, nextShown: false });
    };

    let lastSave = 0;
    const save = (done = false) => {
      if (!video.duration || !isFinite(video.duration)) return;
      saveProgress({ videoId: ctx.videoId, metaId: m.id, type: m.type, name: m.name, poster: m.poster, background: m.background,
        season: v ? v.season : null, episode: v ? v.episode : null, episodeTitle: v ? v.title : null,
        position: Math.round((done ? video.duration : video.currentTime) * 1000), duration: Math.round(video.duration * 1000), updatedAt: Date.now() });
    };
    el._save = () => save();
    video.addEventListener("timeupdate", () => {
      if (Date.now() - lastSave > 5000) { lastSave = Date.now(); save(); }
      if (m.type === "series" && !ctx.nextShown && video.duration - video.currentTime < 25 && video.duration > 60) { ctx.nextShown = true; showNext(ctx, video); }
    });
    video.addEventListener("pause", () => save());
    video.addEventListener("ended", () => {
      // Certains lecteurs annoncent « fin » quand le réseau coupe : loin de la vraie fin, on reprend au lieu de marquer « vu »
      if (REC.started && m.type !== "tv" && video.duration > 120 && livePos < video.duration - 60) return fail("La source ne répond plus");
      save(true); if (m.type === "series" && !ctx.nextCancelled) playNext(ctx); else closePlayer(); });
    let failed = false;
    const fail = (why, final) => {
      if (failed || (useMpv ? !video.alive : !document.body.contains(video))) return;
      if (REC.started && !final) return restart(why);
      if (!useMpv && MPV() && m.type !== "tv" && !ctx.forceMpv) { failed = true; const t = video.currentTime || 0; closePlayer(); openPlayer({ ...ctx, forceMpv: true, forceNative: false, start: t > 5 ? t : ctx.start }); return; }
      if (!final && !/^Format/.test(why)) return restart(why);
      failed = true;
      if (useMpv) { video.alive = false; clearInterval(video._poll); }
      const nx = nextSource(s);
      el.insertAdjacentHTML("beforeend", `<div class="err"><div class="card"><b style="font-size:20px">${esc(why)}</b>
        <div class="muted">${isIOS ? "L'iPhone ne lit que certains formats. Choisis une autre source (MP4), ou ouvre celle-ci dans VLC / Infuse." : WEB_ONLY() ? "Ce navigateur ne lit pas toujours tous les formats (MKV, Dolby, DTS…). Essaie une source en MP4, ou ouvre celle-ci dans VLC. L'appli TVO les lit tous." : "Cette source ne répond pas ou n'est pas lisible ici."} ${nx ? "La suivante dans la liste est prête." : ""}</div>
        ${nx ? `<button class="btn primary" id="eNext">Essayer la source suivante</button>` : ""}${WEB_ONLY() ? `<button class="btn" id="eDiag">Tester la compatibilité (lien web)</button>` : ""}<button class="btn" id="eVlc">Ouvrir dans VLC</button>${isIOS ? `<button class="btn" id="eInfuse">Ouvrir dans Infuse</button>` : ""}<button class="btn" id="eBack">Retour aux sources</button></div></div>`);
      if (nx) $("#eNext").addEventListener("click", () => { closePlayer(); playStream(m, nx, ctx.videoId); });
      $("#eVlc").addEventListener("click", () => { location.href = isIOS ? "vlc-x-callback://x-callback-url/stream?url=" + enc(s.url) : "vlc://" + s.url; });
      const inf = $("#eInfuse"); if (inf) inf.addEventListener("click", () => { location.href = "infuse://x-callback-url/play?url=" + enc(s.url); });
      $("#eBack").addEventListener("click", closePlayer);
      const dg = $("#eDiag"); if (dg) dg.addEventListener("click", () => webDiag(s, el));
    };
    video.addEventListener("error", () => fail("Lecture impossible"));
    // iPhone : le lecteur intégré ne lit pas les MKV / AVI. On le dit tout de suite au lieu de charger dans le vide.
    const label = (s.name + " " + (s.title || "") + " " + s.url).toLowerCase();
    if (isIOS && iosBad(s)) setTimeout(() => fail("Format non lisible par l'iPhone (MKV, DTS…)"), 60); // navigateur de bureau : on essaie quand même (le délai de 15 s propose la source suivante)
    // Si rien ne démarre au bout de 15 s, on propose tout de suite une autre source au lieu d'attendre
    const watchdog = setTimeout(() => { if (!video.currentTime && video.readyState < 3) fail("La vidéo ne démarre pas"); }, useMpv ? 30000 : 15000);
    video.addEventListener("playing", () => clearTimeout(watchdog), { once: true });
    // Android : le lecteur du téléphone ne sait pas lire le son Dolby (AC3, E-AC3, DTS) de beaucoup de films.
    // L'image passe mais pas le son : on le détecte et on propose VLC, qui lit ces sons.
    if (!isIOS && !useMpv && m.type !== "tv") video.addEventListener("playing", () => setTimeout(() => {
      if (!document.body.contains(video) || video.paused || video.currentTime < 2 || video.muted) return;
      if (typeof video.webkitAudioDecodedByteCount !== "number" || video.webkitAudioDecodedByteCount > 0) return;
      if (el.querySelector(".noaudio")) return;
      el.insertAdjacentHTML("beforeend", `<div class="noaudio"><b>Pas de son ?</b><span>Ce film a un son Dolby que le lecteur du téléphone ne lit pas. VLC le lit.</span>
        <div class="na-btns"><button class="btn primary sm" id="naVlc">Ouvrir dans VLC</button><button class="btn sm" id="naX">Fermer</button></div></div>`);
      const goVlc = () => { save(false); location.href = "vlc://" + s.url; };
      $("#naVlc").addEventListener("click", goVlc);
      $("#naX").addEventListener("click", () => { const n = el.querySelector(".noaudio"); if (n) n.remove(); });
    }, 4000), { once: true });
    // Vidéo factice de 8 s envoyée par certains add-ons à la place du film (lien expiré ou débrideur manquant)
    video.addEventListener("loadedmetadata", () => { if (video.duration > 0 && video.duration < 20 && m.type !== "tv") setTimeout(() => fail("Cette source envoie une vidéo d'erreur"), 1500); }, { once: true });
    // Comme une vraie vidéo : le film démarre à l'horizontale (on peut ensuite tourner librement)
    setOrient("landscape");
  }

  function showNext(ctx, video) {
    const el = $("#player");
    const box = document.createElement("div");
    box.className = "next";
    box.innerHTML = `<b>Épisode suivant</b><div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
      <button class="btn primary" id="nNow">Lire</button><button class="btn" id="nNo">Annuler</button></div>`;
    el.appendChild(box);
    $("#nNow").addEventListener("click", () => { box.remove(); playNext(ctx); });
    $("#nNo").addEventListener("click", () => { ctx.nextCancelled = true; box.remove(); });
  }

  async function playNext(ctx) {
    const i = ctx.m.episodes.findIndex((e) => e.id === ctx.videoId);
    const next = ctx.m.episodes[i + 1];
    if (!next) return closePlayer();
    return playEpisode(ctx, next);
  }
  /** Lance n'importe quel épisode de la série (suivant, précédent ou choisi dans la liste), en gardant la même source si possible. */
  async function playEpisode(ctx, next) {
    const { m } = ctx;
    // Épisode déjà téléchargé : lecture hors connexion ; en lecture hors connexion, on ne cherche pas de source en ligne
    const dd = typeof dlGet === "function" ? dlGet(next.id) : null;
    if (dd && dd.state === "done" && dd.path) { closePlayer(); return dlPlay(dd); }
    if (ctx.offline) { closePlayer(); return toast("L'épisode suivant n'est pas téléchargé."); }
    toast("Recherche de l'épisode…");
    const all = await streams(m.type, next.id).done;
    const ok = all.filter((x) => x.url && !x.needsHeaders).sort((a, b) => iosBad(a) - iosBad(b));
    const pick = ok.find((x) => ctx.s.bingeGroup && x.bingeGroup === ctx.s.bingeGroup)
      || ok.filter((x) => x.addonName === ctx.s.addonName && !iosBad(x)).sort((a, b) => b.quality - a.quality)[0]
      || ok.filter((x) => !iosBad(x)).sort((a, b) => b.quality - a.quality)[0]
      || ok[0];
    if (!pick) return toast("Aucune source pour cet épisode");
    closePlayer();
    const subs = mergeSubs([pick.subtitles, await subtitles(m.type, next.id).catch(() => [])]);
    openPlayer({ m, s: pick, v: next, videoId: next.id, start: 0, subs });
  }
  // Ce que contient le fichier, lu dans son nom (rien n'est inventé) : type, image, son
  const srcRelease = (s) => { const t = `${s.name} ${s.title}`;
    return ([[/remux/i, "Remux"], [/web[ ._-]?dl/i, "WEB-DL"], [/web[ ._-]?rip/i, "WEBRip"], [/hd[ ._-]?light|4k[ ._-]?light/i, "HDLight"], [/blu[ ._-]?ray|\bbd[ ._-]?rip|\bbr[ ._-]?rip/i, "BluRay"],
      [/dvd[ ._-]?rip|\bdvd\b/i, "DVD"], [/hdtv|tv[ ._-]?rip/i, "TV"], [/(?<![a-z])web(?![a-z])/i, "WEB"], [/(?<![a-z])(cam|hd[ ._-]?cam|telesync|hd[ ._-]?ts)(?![a-z])/i, "Filmé en salle"]].find(([re]) => re.test(t)) || [])[1] || ""; };
  const srcTechs = (s) => { const t = `${s.name} ${s.title}`, o = [], ch = (t.match(/(?<![0-9])([257])[. ]([01])(?![0-9])/) || []).slice(1).join(".");
    if (/dolby[ ._-]?vision|\bdovi\b|\bdv\b/i.test(t)) o.push("Dolby Vision");
    if (/hdr10(\+|plus)/i.test(t)) o.push("HDR10+"); else if (/\bhdr(10)?\b/i.test(t)) o.push("HDR");
    if (/\bav1\b/i.test(t)) o.push("AV1"); else if (/hevc|x265|h[ .]?265/i.test(t)) o.push("HEVC"); else if (/x264|h[ .]?264|\bavc\b/i.test(t)) o.push("H.264"); else if (/\bvc-?1\b/i.test(t)) o.push("VC-1");
    const a = /atmos/i.test(t) ? "Dolby Atmos" : /truehd/i.test(t) ? "TrueHD" : /dts[ ._:-]?x\b/i.test(t) ? "DTS:X" : /dts[ ._-]?hd/i.test(t) ? "DTS-HD" : /\bdts\b/i.test(t) ? "DTS"
      : /e-?ac-?3|ddp|dd\+/i.test(t) ? "Dolby Digital+" : /\bac-?3\b|\bdd5/i.test(t) ? "Dolby Digital" : /\baac/i.test(t) ? "AAC" : "";
    if (a || ch) o.push([a, ch].filter(Boolean).join(" "));
    return o; };
  const srcSize = (s) => { const r = `${s.name || ""} ${s.title || ""}`.match(/(\d+(?:[.,]\d+)?)\s?(TB|To|GB|Go|MB|Mo)\b/i); return r ? r[1].replace(".", ",") + " " + ({ t: "To", g: "Go", m: "Mo" })[r[2][0].toLowerCase()] : ""; };
  /** Sources dans le lecteur : passer à une autre source à la même seconde. */
  function sourcesSheet(ctx, at) {
    const sh = $("#pSheet"); if (!sh) return;
    const list = (SRC_QUEUE && SRC_QUEUE.videoId === ctx.videoId ? SRC_QUEUE.list : [ctx.s]).filter((x) => x.url).slice(0, 30);
    const isCur = (x) => x === ctx.s || x.url === ctx.s.url;
    sh.hidden = false; sh.className = "nf-sheet nv2-side";
    sh.innerHTML = `<div class="sd-head"><h2>Sources</h2><button class="sd-close" id="sdClose">Fermer</button></div>
      <div class="sd-list">${[["En cours", isCur], ["Autres sources", (x) => !isCur(x)]].map(([t, f]) => { const g = list.map((x, i) => [x, i]).filter(([x]) => f(x)); if (!g.length) return "";
        return `<h3 class="sd-sub">${t}${g.length > 1 ? ` (${g.length})` : ""}</h3>` + g.map(([x, i]) => { const q = x.quality || 0, l = srcLang(x), rel = srcRelease(x), tech = srcTechs(x);
          const file = String(x.title || x.name || "").split("\n").find((y) => y.trim()) || "";
          return `<button class="sd-src${isCur(x) ? " cur" : ""}" data-i="${i}"><span class="q${q === 4 ? " uhd" : ""}"><b>${q ? qLabel(q) : "Auto"}</b><small>${srcSize(x)}</small></span>
          <span class="tx"><span class="t1">${l ? `<i class="l-${l.toLowerCase()}">${l}</i>` : ""}<b>${esc(rel || x.addonName || "")}</b></span>
          ${tech.length ? `<small>${tech.map(esc).join(" · ")}</small>` : ""}<em>${esc([rel ? x.addonName : "", file.replace(/\.(mkv|mp4|avi|m4v|ts|webm)$/i, "").replace(/(?<=\w)[._](?=\w)/g, " ")].filter(Boolean).join(" · ").slice(0, 120))}</em></span></button>`; }).join(""); }).join("")}</div>`;
    sh.onclick = (ev) => { if (ev.target === sh) sh.hidden = true; ev.stopPropagation(); };
    $("#sdClose").onclick = (ev) => { ev.stopPropagation(); sh.hidden = true; };
    sh.querySelectorAll("[data-i]").forEach((b) => b.addEventListener("click", (ev) => { ev.stopPropagation(); const x = list[+b.dataset.i];
      if (!x || isCur(x)) { sh.hidden = true; return; }
      closePlayer(); openPlayer({ ...ctx, s: x, start: at > 2 ? at : ctx.start, forceNative: false, forceMpv: false }); }));
  }

  /** Liste des épisodes dans le lecteur : changer d'épisode sans quitter la lecture. */
  function episodesSheet(ctx, season) {
    const sh = $("#pSheet"); if (!sh) return;
    const curSeason = ctx.v && ctx.v.season;
    const seasons = [...new Set(ctx.m.episodes.map((e) => e.season).filter((x) => x != null))].sort((x, y) => (x === 0) - (y === 0) || x - y);
    const ss = season != null ? season : curSeason != null ? curSeason : seasons[0];
    const eps = ctx.m.episodes.filter((e) => e.season === ss);
    const fdate = (d) => { const t = d ? new Date(d) : null; return t && !isNaN(t) ? t.toLocaleDateString("fr-FR", { day: "numeric", month: "long", year: "numeric" }) : ""; };
    sh.hidden = false; sh.className = "nf-sheet nv2-side";
    sh.innerHTML = `<div class="sd-head"><h2>Épisodes</h2><button class="sd-close" id="epClose">Fermer</button></div>
      <div class="sd-seasons">${seasons.map((n) => `<button class="${n === ss ? "on" : ""}" data-ss="${n}">${n === 0 ? "Bonus" : "Saison " + n}</button>`).join("")}</div>
      <div class="sd-list">${eps.map((e) => `<button class="sd-ep${e.id === ctx.videoId ? " cur" : ""}" data-ep="${esc(e.id)}">
          <span class="th">${e.thumbnail || ctx.m.background ? `<img src="${esc(e.thumbnail || ctx.m.background)}" alt="" loading="lazy" decoding="async">` : ""}<i>S${e.season}E${e.episode}</i></span>
          <span class="tx"><b>${esc(e.title || "Épisode " + e.episode)}</b>${fdate(e.released) ? `<small>${fdate(e.released)}</small>` : ""}${e.overview ? `<span class="ov">${esc(e.overview)}</span>` : ""}</span></button>`).join("") || `<div class="small muted">Aucun épisode.</div>`}</div>`;
    sh.onclick = (ev) => { if (ev.target === sh) sh.hidden = true; ev.stopPropagation(); };
    $("#epClose").onclick = (ev) => { ev.stopPropagation(); sh.hidden = true; };
    sh.querySelectorAll("[data-ss]").forEach((b) => b.addEventListener("click", (ev) => { ev.stopPropagation(); episodesSheet(ctx, Number(b.dataset.ss)); }));
    sh.querySelectorAll("[data-ep]").forEach((b) => b.addEventListener("click", (ev) => { ev.stopPropagation(); const e = ctx.m.episodes.find((x) => x.id === b.dataset.ep); if (e && e.id !== ctx.videoId) playEpisode(ctx, e); else sh.hidden = true; }));
    const cur = sh.querySelector(".sd-ep.cur"); if (cur) cur.scrollIntoView({ block: "center" });
    const on = sh.querySelector(".sd-seasons .on"); if (on) on.scrollIntoView({ inline: "center", block: "nearest" });
  }


  // ------------------------------------------------------------------ mises à jour (automatiques, sans réinstaller)
  let updateInfo = null;
  const cleanNotes = (b) => String(b || "").split("\n").map((l) => l.trim())
    .filter((l) => l && !/^- TVO-|^Co-Authored-By|^Claude-Session|^https?:\/\//i.test(l)).join("\n");
  /** Nouveautés de toutes les versions publiées depuis `fromCode` (exclu) jusqu'à `toCode` (inclus). */
  async function releaseNotes(fromCode, toCode) {
    try {
      const list = await getJson(`https://api.github.com/repos/${VERSION.repo}/releases?per_page=30`, 10000);
      return list.map((r) => ({ code: parseInt(String(r.tag_name || "").split(".").pop(), 10) || 0, name: String(r.tag_name || "").replace(/^v/, ""), notes: cleanNotes(r.body) }))
        .filter((r) => r.code > fromCode && r.code <= toCode && r.notes).sort((a, b) => b.code - a.code);
    } catch { return []; }
  }
  /** Chaque ligne de nouveauté est rangée par appareil : TV, téléphone, ou tous. */
  function noteDev(line) {
    const l = line.replace(/^[-•]\s*/, "");
    if (/^(TV|Android TV|Télé)\b/i.test(l)) return { dev: "tv", text: l.replace(/^(TV|Android TV|Télé)\s*:?\s*/i, "") };
    if (/^(Mobile|Lecteur mobile|iPhone|Téléphone|Android|Mac)\b/i.test(l)) return { dev: "phone", text: l.replace(/^(Mobile|Téléphone)\s*:?\s*/i, "") };
    return { dev: "all", text: l };
  }
  const devName = () => (document.documentElement.classList.contains("mac") ? "ce Mac" : isIOS ? "cet iPhone" : "ce téléphone");
  /** Bannière commune (mise à jour, nouveautés, AllDebrid) : carte en haut de l'écran, sous l'heure et la batterie. */
  const NT_IC = { update: "⬆", ok: "✓", warn: "!", danger: "!" };
  function notice(o) {
    const old = $("#" + o.id); if (old) old.remove();
    const b = document.createElement("div"); b.id = o.id; b.className = "ntc " + (o.tone || "update"); b.setAttribute("role", "status");
    b.innerHTML = `<div class="ntc-row"><span class="ntc-ic">${NT_IC[o.tone || "update"]}</span>
        <span class="ntc-t"><b>${esc(o.title)}</b>${o.sub ? `<small>${esc(o.sub)}</small>` : ""}</span>
        <button class="ntc-x" aria-label="Fermer">✕</button></div>
      ${o.lines && o.lines.length ? `<ul class="ntc-lines">${o.lines.map((l) => `<li>${esc(l)}</li>`).join("")}</ul>` : ""}
      <div class="ntc-prog" hidden><i></i></div>
      ${o.actions && o.actions.length ? `<div class="ntc-acts">${o.actions.map((a, i) => `<button class="btn sm ${a.primary ? "primary" : "ghost"}" data-i="${i}">${esc(a.label)}</button>`).join("")}</div>` : ""}`;
    document.body.appendChild(b);
    requestAnimationFrame(() => b.classList.add("on"));
    let t = o.timeout ? setTimeout(() => close(), o.timeout) : null;
    const close = () => { clearTimeout(t); b.classList.remove("on"); setTimeout(() => b.remove(), 250); if (o.onClose) o.onClose(); };
    b.querySelector(".ntc-x").addEventListener("click", close);
    b.querySelectorAll("[data-i]").forEach((btn) => btn.addEventListener("click", () => { clearTimeout(t); t = null; o.actions[+btn.dataset.i].run(b, btn, close); }));
    b.addEventListener("pointerdown", () => { clearTimeout(t); t = null; }, { once: true }); // on garde la bannière si on la touche
    return { el: b, close, sub: (txt) => { const sm = b.querySelector(".ntc-t small"); if (sm) sm.textContent = txt; },
      progress: (f) => { const p = b.querySelector(".ntc-prog"); p.hidden = f == null; if (f != null) p.firstElementChild.style.width = Math.round(f * 100) + "%"; } };
  }
  const phoneNotes = (list) => list.flatMap((r) => r.notes.split("\n").map(noteDev).filter((n) => n.dev !== "tv" && n.text).map((n) => n.text));
  /** Après une mise à jour : ce qui change sur CET appareil (3 lignes, « Tout voir » pour le reste). */
  function showWhatsNew(list, name) {
    const items = phoneNotes(list);
    if (!items.length) return;
    const n = notice({ id: "wnBar", tone: "ok", title: `TVO ${name} est installé`, sub: `${items.length} nouveauté${items.length > 1 ? "s" : ""} sur ${devName()}`,
      lines: items.slice(0, 3), timeout: 10000,
      actions: items.length > 3 ? [{ label: "Tout voir", run: (b, btn) => { const ul = b.querySelector(".ntc-lines"); ul.innerHTML = items.map((l) => `<li>${esc(l)}</li>`).join(""); ul.classList.add("all"); btn.remove(); } }] : [] });
    return n;
  }
  async function latestRelease() {
    // Version la plus haute parmi les dernières publications (« latest » peut être en retard si deux compilations finissent dans le désordre)
    const list = await getJson(`https://api.github.com/repos/${VERSION.repo}/releases?per_page=15`, 10000);
    const best = list.filter((r) => !r.draft).map((r) => ({ code: parseInt(String(r.tag_name || "").split(".").pop(), 10) || 0, tag: r.tag_name, name: String(r.tag_name || "").replace(/^v/, ""), notes: cleanNotes(r.body), assets: r.assets || [] }))
      .sort((x, y) => y.code - x.code)[0];
    if (!best) throw new Error("no release");
    return best;
  }
  /** Regarde s'il existe une nouvelle version (sans rien installer). */
  async function checkUpdate() {
    if (!VERSION.code) return null;
    try { const rel = await latestRelease(); if (rel.code > VERSION.code) { updateInfo = rel; return rel; } } catch {}
    return null;
  }
  /** Mise à jour disponible : version, ce qui change, « Installer » (barre de progression), « Plus tard » (redemande dans 12 h). */
  function showUpdateBanner(rel, force = false) {
    if (!rel) return;
    const sn = LS.get("upd_snooze", null);
    if (!force && sn && sn.code === rel.code && Date.now() < sn.until) return;
    const lines = phoneNotes([{ notes: rel.notes || "" }]).slice(0, 2);
    notice({ id: "updBanner", tone: "update", title: "Nouvelle version disponible", sub: `TVO ${rel.name} · tu as la ${VERSION.name} · tes réglages sont conservés`, lines,
      onClose: () => LS.set("upd_snooze", { code: rel.code, until: Date.now() + 12 * 3600e3 }),
      actions: [
        { label: "Mettre à jour", primary: true, run: async (b, btn) => {
          btn.disabled = true; btn.textContent = "Téléchargement…";
          const later = b.querySelector('[data-i="1"]'); if (later) later.hidden = true; // pas de « Plus tard » pendant le téléchargement
          const pr = b.querySelector(".ntc-prog"); pr.hidden = false; pr.classList.add("busy");
          if (await autoUpdate(true)) { btn.textContent = "Redémarrage…"; applyUpdate(); }
          else { pr.hidden = true; btn.disabled = false; btn.textContent = "Réessayer"; if (later) later.hidden = false; toast("Échec du téléchargement, vérifie ta connexion."); }
        } },
        { label: "Plus tard", run: (b, btn, close) => close() },
      ] });
  }
  /** Télécharge le nouveau code de l'appli et le garde pour les prochains démarrages. */
  async function autoUpdate(force = false) {
    if (!VERSION.code && !force) return false;
    try {
      const rel = await latestRelease();
      if (!(rel.code > VERSION.code)) return false;
      const raw = `https://raw.githubusercontent.com/${VERSION.repo}/${rel.tag}/mobile/www/`;
      const [js, css] = await Promise.all(["app.js", "app.css"].map(async (f) => {
        const r = await fetch(raw + f, { cache: "no-store" });
        if (!r.ok) throw new Error("HTTP " + r.status);
        return r.text();
      }));
      if (js.length < 10000 || css.length < 1000) return false;
      localStorage.setItem("tvo.bundle", JSON.stringify({ code: rel.code, name: rel.name, js, css }));
      updateInfo = rel;
      return true;
    } catch { return false; }
  }
  /** Mise à jour complète mobile : APK installable sur Android, IPA à ouvrir dans KSign/ESign sur iOS.
   *  Les restrictions iOS interdisent à une application de s'auto-installer comme un APK Android. */
  async function mobileFullUpdate() {
    if ((!ANDROID_APP() && !isIOS) || !VERSION.repo) return;
    let rel, need;
    try {
      rel = await latestRelease();
      need = await getJson(`https://raw.githubusercontent.com/${VERSION.repo}/${rel.tag}/mobile/native.json`, 8000);
    } catch { return; }
    const platform = ANDROID_APP() ? "android" : "ios";
    if (!need || !(need[platform] > SHELL)) return;
    const assetName = ANDROID_APP() ? `Android-Mobile-${rel.name}.apk` : `TVO-iOS-${rel.name}.ipa`;
    const asset = (rel.assets || []).find((a) => a.name === assetName)
      || (rel.assets || []).find((a) => a.name === (ANDROID_APP() ? "Android-Mobile.apk" : "TVO-iOS.ipa"));
    const url = asset && asset.browser_download_url
      ? asset.browser_download_url
      : `https://github.com/${VERSION.repo}/releases/download/${rel.tag}/${assetName}`;
    const P = ANDROID_APP() && window.Capacitor && Capacitor.isPluginAvailable && Capacitor.isPluginAvailable("TvoUpdate") ? Capacitor.Plugins.TvoUpdate : null;
    notice({ id: "fullUpd", tone: "update", title: "Nouvelle version de l'appli", sub: `TVO ${rel.name} · installation complète, tes réglages sont conservés`,
      lines: [ANDROID_APP()
        ? "La mise à jour complète va télécharger l'APK puis ouvrir l'installateur Android."
        : "Télécharge l'IPA puis ouvre-la dans KSign ou ESign pour installer la mise à jour par-dessus TVO. iOS ne permet pas l'installation automatique depuis l'application."],
      actions: [
        { label: ANDROID_APP() ? "Installer" : "Télécharger l'IPA", primary: true, run: async (b, btn) => {
          if (!ANDROID_APP()) { window.open(url, "_system"); return; }
          if (!P) { window.open(url, "_system"); return; }
          btn.disabled = true; btn.textContent = "Téléchargement…";
          const pr = b.querySelector(".ntc-prog"); if (pr) { pr.hidden = false; pr.classList.add("busy"); }
          let h = null;
          try {
            h = await P.addListener("progress", (e) => { if (e.pct >= 0) btn.textContent = `Téléchargement ${e.pct} %`; });
            const r = await P.install({ url });
            if (r && r.needsPermission) { toast("Autorise TVO à installer des applis, puis reviens et appuie à nouveau sur Installer", 6000); btn.textContent = "Installer"; }
            else btn.textContent = "Installation…";
          } catch (e) { toast(String((e && e.message) || "Échec du téléchargement"), 5000); btn.textContent = "Réessayer"; }
          finally { btn.disabled = false; if (pr) pr.hidden = true; try { if (h) h.remove(); } catch { /* */ } }
        } },
        { label: "Plus tard", run: (b, btn, close) => close() },
      ] });
  }
  function applyUpdate() {
    if (!$("#player").hidden) return; // ne jamais couper une vidéo
    LS.set("seen_code", VERSION.code); // le récapitulatif s'affichera après le redémarrage
    const ub = $("#updBanner"); if (ub) { const sm = ub.querySelector(".ntc-t small"); if (sm) sm.textContent = "Installation…"; } else toast(`Installation de TVO ${updateInfo.name}…`);
    setTimeout(() => location.reload(), 600);
  }

  // ------------------------------------------------------------------ routeur
  // ------------------------------------------------------------------ animations
  const reduceMotion = matchMedia("(prefers-reduced-motion: reduce)").matches;
  const revealIO = "IntersectionObserver" in window ? new IntersectionObserver((es) => es.forEach((e) => {
    if (e.isIntersecting) { e.target.classList.add("in"); revealIO.unobserve(e.target); }
  }), { rootMargin: "0px 0px -6% 0px", threshold: 0.05 }) : null;
  function revealAll(root) {
    if (reduceMotion || !revealIO || !app.classList.contains("is-home")) return;
    root.querySelectorAll("#rows > .section").forEach((el) => {
      if (el.classList.contains("rv")) return; el.classList.add("rv"); revealIO.observe(el);
    });
  }

  let ticking = false;
  window.addEventListener("scroll", () => {
    if (ticking || reduceMotion || !app.classList.contains("is-home")) return; ticking = true;
    requestAnimationFrame(() => {
      const y = window.scrollY;
      document.body.classList.toggle("scrolled", y > 12);

      ticking = false;
    });
  }, { passive: true });

  // Bouton Retour (télécommande / Android) : revient en arrière, ou quitte l'appli depuis l'accueil.
  try {
    const CapApp = window.Capacitor && window.Capacitor.Plugins && window.Capacitor.Plugins.App;
    if (CapApp && CapApp.addListener) CapApp.addListener("backButton", () => {
      const open = document.querySelector(".tr-sheet, .as-sheet, .pin-sheet");
      if (open) return open.remove();
      if (!$("#player").hidden) { const pl = $("#player"); if (!pl.classList.contains("idle")) { pl.classList.add("idle"); return; } return closePlayer(); } // 1er appui : cacher les boutons, 2e : quitter
      const h = curHash() || "#/home";
      if (h === "#/home" || h === "#/" || h === "" || !acctOk()) return CapApp.exitApp();
      history.length > 1 ? history.back() : setHash("#/home");
    });
  } catch { /* navigateur */ }

  let introDone = false;
  // ---------- Transitions entre les pages (comme une appli iPhone)
  // Onglets : glissement latéral dans le sens de l'onglet choisi ; fiche, réglages… : la page arrive par la droite ;
  // retour : elle repart vers la droite. Sur les appareils récents (View Transitions), l'ancienne et la nouvelle page
  // bougent ensemble ; sinon simple fondu.
  const TAB_ORDER = ["home", "movies", "series", "kids", "list"];
  const NAV = { stack: [], last: null };
  function navKind(hash) {
    const pg = (h) => (h || "").replace(/^#\/?/, "").split("/")[0] || "home";
    const prev = NAV.last;
    if (prev === null || prev === hash) return null;
    const a = TAB_ORDER.indexOf(pg(prev)), b = TAB_ORDER.indexOf(pg(hash));
    let k;
    if (a > -1 && b > -1) { k = b > a ? "tab-r" : "tab-l"; NAV.stack = [hash]; }
    else if (NAV.stack.length > 1 && NAV.stack[NAV.stack.length - 2] === hash) { k = "back"; NAV.stack.pop(); }
    else { k = b > -1 && a === -1 ? "back" : "fwd"; if (b > -1) NAV.stack = [hash]; else NAV.stack.push(hash); }
    if (NAV.stack.length > 40) NAV.stack = NAV.stack.slice(-40);
    return k;
  }
  // Position de défilement par page : au retour (ou quand la page se recharge sur place) on retrouve sa place, comme une appli native
  const SCROLLS = new Map(); let RESTORE_Y = 0;
  function restoreScroll(y) {
    let n = 0, stop = false; const cancel = () => { stop = true; };
    window.addEventListener("touchstart", cancel, { once: true, passive: true }); window.addEventListener("wheel", cancel, { once: true, passive: true });
    const t = setInterval(() => { // la page se remplit au fur et à mesure (réseau) : on attend qu'elle soit assez haute
      const max = document.documentElement.scrollHeight - innerHeight;
      if (stop || n++ > 30) { clearInterval(t); return; }
      if (max >= y - 2) { window.scrollTo(0, y); clearInterval(t); }
    }, 60);
  }
  function route() {
    const hash = curHash() || "#/home";
    if (NAV.last) { SCROLLS.set(NAV.last, window.scrollY); if (SCROLLS.size > 60) SCROLLS.delete(SCROLLS.keys().next().value); }
    const kind = navKind(hash);
    RESTORE_Y = kind === "back" || (kind === null && NAV.last === hash) ? SCROLLS.get(hash) || 0 : 0;
    NAV.last = hash;
    const calm = matchMedia("(prefers-reduced-motion: reduce)").matches;
    // Onglets : changement instantané (comme les applis iPhone). Glissement seulement pour ouvrir / quitter une fiche.
    if (kind && (kind === "fwd" || kind === "back") && LS.get("page_anim", false) && !calm && document.startViewTransition && $("#player").hidden && !document.getElementById("splash")) {
      document.documentElement.dataset.vt = kind;
      // Sécurité : si la transition ne démarre pas vite (appareil lent, onglet en arrière-plan), la page s'affiche quand même
      let done = false;
      const clear = () => { if (document.documentElement.dataset.vt === kind) delete document.documentElement.dataset.vt; };
      try {
        const t = document.startViewTransition(() => { if (done) return; done = true; routeInner(true); });
        t.finished.finally(clear);
        setTimeout(() => { if (done) return; done = true; try { t.skipTransition(); } catch { /* */ } clear(); routeInner(false); }, 350);
        setTimeout(clear, 1200);
        return;
      } catch { /* */ }
    }
    routeInner(false);
  }
  function routeInner(vt) {
    if (!$("#player").hidden) closePlayer();
    applyAccent(accentFor(S.profile));
    const parts = curHash().replace(/^#\/?/, "").split("/").map(decodeURIComponent);
    const isHome = (parts[0] || "home") === "home";
    app.classList.toggle("is-home", isHome);

    const [page, a, b, c] = parts;
    window.scrollTo(0, 0);
    if (RESTORE_Y > 60) { const y = RESTORE_Y; RESTORE_Y = 0; restoreScroll(y); } else RESTORE_Y = 0;
    // Transition douce entre les pages : simple fondu court (pas de flash, pas de glissement)
    app.classList.remove("pg-in"); // plus de fondu : la nouvelle page s'affiche directement, sans clignotement
    if (page === "legal") return screenLegal(a);
    // Lien du QR code famille : connexion directe avec le code (si l'appareil n'est pas déjà connecté)
    if (page === "join") {
      const c = String(a || "").replace(/\D/g, "");
      if (acctOk()) { toast("Cet appareil est déjà connecté à un compte"); setHash("#/profiles"); return; }
      if (c.length === 6) pendingJoin = c;
      if (MASK_URL) { VHASH = "#/"; history.replaceState({ tvoH: "#/" }, "", location.pathname + location.search); } else history.replaceState(null, "", "#/");
      return screenAuth();
    }
    if (!acct() || !(acct().token || acct().device)) return screenAuth();
    if (!acctOk()) return screenBlocked();
    if (page === "accounts") return screenAccounts();
    if (page === "activity") return screenActivity(a, b);
    if (page === "profile") return screenProfileEdit(a);
    if (page === "profiles" || !S.profile) return screenProfiles();
    // Profil enfant : seulement Kids (son accueil), Ma liste, les fiches et la lecture ; tout le reste renvoie vers Kids
    document.body.classList.toggle("kidsprof", !!S.profile.kids);
    // Réglages : réservés au profil administrateur
    document.body.classList.toggle("noadmin", !isAdmin(S.profile));
    if (page === "settings" && !isAdmin(S.profile)) { setHash(S.profile.kids ? "#/kids" : "#/"); return; }
    if (S.profile.kids && !["kids", "list", "search", "catalog", "title", "sources", "collection", "person", "legal", "soiree"].includes(page)) { setHash("#/kids"); return; }
    switch (page) {
      case "home": case "": case undefined: return screenBrowse(null);
      case "movies": return screenBrowse("movie");
      case "kids": return screenKids();
      case "live": return screenLive();
      case "discover": return screenDiscover();
      case "soiree": return screenSoiree(a === "kids", b);
      case "person": return screenPerson(a);
      case "provider": return screenProvider(a);
      case "studio": return screenStudio(a, b, c);
      case "platforms": return screenPlatforms();
      case "studios": return screenStudios(a);
      case "collections": return screenCollections(a);
      case "collection": return screenCollection(a);
      case "catalog": return screenCatalog(a);
      case "series": return screenBrowse("series");
      case "list": return screenList();
      case "search": return screenSearch();
      case "settings": return screenSettings();
      case "addon-add": return screenAddonAdd();
      case "title": return screenTitle(a, b);
      case "genre": return screenGenre(a, b);
      case "sources": return screenSources(a, b, c);
      default: return screenBrowse(null);
    }
  }

  // Pas de zoom (pincement ou double appui) sur iPhone
  ["gesturestart", "gesturechange", "gestureend"].forEach((ev) => document.addEventListener(ev, (e) => e.preventDefault(), { passive: false }));
  // (le double appui est déjà bloqué par touch-action: manipulation ; l'ancien anti-double-appui avalait les appuis rapides, ex. code PIN)

  // ------------------------------------------------------------------ démarrage
  const cur = LS.get("current", null);
  const curP = S.profiles.find((p) => p.id === cur);
  if (curP) selectProfile(curP); // téléphone : reprend le dernier profil utilisé (la télé, elle, redemande toujours)
  maskUrl();
  window.addEventListener("hashchange", () => { maskUrl(); route(); });
  // Retour / avance du navigateur : l'adresse ne change pas, la page vient de l'historique
  if (MASK_URL) window.addEventListener("popstate", (e) => { if (e.state && e.state.tvoH && !location.hash) { VHASH = e.state.tvoH; route(); } });
  document.addEventListener("visibilitychange", () => {
    if (document.hidden) { const el = $("#player"); if (el._save && !el.hidden) el._save(); syncNow(); }
    else syncNow().then((ch) => { if (ch && $("#player").hidden) route(); });
  });
  if (!curHash() || curHash() === "#/home") setHash(S.profile ? "#/home" : "#/profiles");
  route();
  const wasOn = proxyOk;
  checkProxy().then((ok) => { if (ok !== wasOn && $("#player").hidden) { cache.clear(); route(); } });
  syncNow().then((ch) => { if (ch && $("#player").hidden) route(); }).finally(() => refreshAddons());
  setInterval(() => document.hidden || syncNow(), 120000);
  acctRefresh().then(() => { if (!acctOk() && !curHash().startsWith("#/legal")) route(); });
  setInterval(() => { if (!document.hidden) acctRefresh().then(() => { if (!acctOk() && !curHash().startsWith("#/legal")) route(); }); }, 30 * 60000);
  // Retour dans l'appli après plus d'une heure : on vide les catalogues et on recharge la page de catalogue ouverte (dernières nouveautés)
  let leftAt = 0;
  document.addEventListener("visibilitychange", () => {
    if (document.hidden) { leftAt = Date.now(); return; }
    if (!leftAt || Date.now() - leftAt < 3600000) return;
    leftAt = 0; cache.clear(); metaCache.clear(); refreshRemote();
    const h = (curHash().replace(/^#\/?/, "").split("/")[0] || "home");
    const pl = $("#player"); if (pl && !pl.hidden) return;
    if (["home", "movies", "series", "kids", "discover", "films", "series"].includes(h)) route();
  });
  // L'accueil s'ouvre immédiatement : aucune requête réseau ne doit retenir le splash.
  (() => {
    const sp = $("#splash"), msg = $("#splashMsg"), t0 = Date.now();
    if (msg) msg.textContent = "Version " + VERSION.name;
    const finishSplash = (status) => {
      if (window.TVO_BOOT_READY) return;
      window.TVO_BOOT_READY = true;
      if (window.TVO_BOOT_FAILSAFE) clearTimeout(window.TVO_BOOT_FAILSAFE);
      if (msg && status) msg.textContent = status;
      const seen = LS.get("seen_code", null);
      if (VERSION.code) {
        if (seen !== null && VERSION.code > seen) releaseNotes(seen, VERSION.code).then((l) => showWhatsNew(l, VERSION.name)).catch(() => {});
        LS.set("seen_code", VERSION.code);
      }
      // Le logo a le temps de se poser avant le fondu ; un appui sur l'écran passe directement à la suite
      let left = false;
      const leave = () => {
        if (left || !sp || !sp.isConnected) return;
        left = true;
        introBoom();
        // Une seule couche bouge : l'écran d'ouverture s'efface, l'accueil est déjà affiché dessous, immobile
        sp.classList.add("hide"); setTimeout(() => sp.remove(), 500);
      };
      if (sp) sp.addEventListener("pointerdown", leave, { once: true });
      setTimeout(leave, Math.max(0, SP_HOLD - (performance.now() - SP_T0)));
      setTimeout(() => wallRefresh(!!(S.profile && S.profile.kids)).catch(() => {}), 6000);
      setTimeout(adExpiryAlert, 3500);
    };
    const watchdog = setTimeout(() => finishSplash("Connexion lente — ouverture de TVO"), 8000);
    // Les données distantes sont facultatives et ne bloquent jamais l'écran d'accueil.
    refreshRemote().catch(() => {});
    finishSplash();

    // Recherche et téléchargement des mises à jour en arrière-plan, après affichage de l'accueil.
    (async () => {
      let rel = null;
      try { rel = await Promise.race([checkUpdate(), sleep(4500).then(() => null)]); } catch { rel = null; }
      await sleep(Math.max(0, 1800 - (Date.now() - t0)));
      let installed = false;
      if (!VERSION.code) {
        installed = await Promise.race([autoUpdate(true).catch(() => false), sleep(5000).then(() => false)]);
      } else if (rel) {
        installed = await Promise.race([autoUpdate(true).catch(() => false), sleep(5000).then(() => false)]);
      }
      if (installed) {
        clearTimeout(watchdog);
        if (rel) updateInfo = rel;
        applyUpdate();
        return;
      }
      if (rel) setTimeout(() => showUpdateBanner(rel), 900);
      else setTimeout(mobileFullUpdate, 1500);
    })().catch(() => {
      // L'échec de GitHub ou du réseau ne change jamais l'état de l'accueil.
    });
  })();
  // Icône déjà choisie avant cette version : on retrouve son nom pour adapter les couleurs
  setTimeout(async () => { try { if (!APPICON()) return; const cur = (await APPICON().getName()).value || "";
    if (cur !== LS.get("icon_theme", "")) { LS.set("icon_theme", cur); setAmb(amb()); applyAccent(accentFor(S.profile)); } } catch { /* */ } }, 1500);
  // Add-ons partagés par l'administrateur : à l'ouverture, puis au plus toutes les 10 min au retour dans l'appli
  setTimeout(fetchShared, 2500);
  document.addEventListener("visibilitychange", () => { if (!document.hidden && Date.now() - (fetchShared.t || 0) > 6e5) { fetchShared.t = Date.now(); fetchShared(); } });
  // Plus de connexion : on propose les téléchargements (comme Netflix)
  const offRoute = () => { if ($("#player").hidden && ["", "#", "#/", "#/home", "#/movies", "#/series", "#/kids"].includes(curHash())) route(); };
  window.addEventListener("offline", () => { offRoute(); if (DLP() && dlMine().some((d) => d.state === "done")) toast("Pas de connexion · tes téléchargements sont dans Ma liste › Téléchargements", 5000); });
  window.addEventListener("online", offRoute);
  // Téléchargements : suivi, expiration et téléchargements intelligents à l'ouverture et au retour dans l'appli
  document.addEventListener("visibilitychange", () => { if (!document.hidden && DLP()) { dlPurge(); dlWatch(); dlSmart(); } });
  setTimeout(() => { if (DLP()) { dlPurge(); dlWatch(); dlSmart(); } }, 4000);
  document.addEventListener("visibilitychange", () => { if (document.hidden && syncTimer) { clearTimeout(syncTimer); syncTimer = null; syncNow(); } });
  // Catalogues frais chaque jour : en revenant dans l'appli après plus d'une heure, ou un autre jour, on vide les caches
  // et la page se recharge (nouveautés, Top 10 du jour). Avant, ils restaient en mémoire tant que l'appli n'était pas fermée.
  let freshAt = Date.now(), hiddenAt = 0;
  const dayOf = (t) => new Date(t).toDateString();
  document.addEventListener("visibilitychange", () => {
    if (document.hidden) { hiddenAt = Date.now(); return; }
    const now = Date.now();
    if ((hiddenAt && now - hiddenAt > 36e5) || dayOf(now) !== dayOf(freshAt)) {
      freshAt = now; cache.clear(); metaCache.clear();
      if ($("#player").hidden && ["", "#", "#/", "#/home", "#/movies", "#/series", "#/kids", "#/discover"].includes(curHash())) route();
    }
  });
  document.addEventListener("visibilitychange", () => { if (!document.hidden) checkUpdate().then(async (r) => { if (!r) return; if ($("#player").hidden && await autoUpdate(true)) applyUpdate(); else showUpdateBanner(r); }); });
})();

// ---- Logos de titre sombres (noir sur fond sombre) : passés en blanc, comme sur la TV ----
(function () {
  const SEL = "img.hlogo, img.logo-img, img.dt-logo, img.nv-logo, .nv-tlogo img";
  const cache = new Map();
  const isDark = (url) => lum(url).then((v) => v >= 0 && v < 0.32);
  const lum = (url) => {
    if (cache.has(url)) return cache.get(url);
    const p = new Promise((res) => {
      const im = new Image(); im.crossOrigin = "anonymous";
      im.onload = () => { try {
        const w = 96, h = Math.max(1, Math.round(96 * im.naturalHeight / (im.naturalWidth || 1)));
        const c = document.createElement("canvas"); c.width = w; c.height = h;
        const x = c.getContext("2d"); x.drawImage(im, 0, 0, w, h);
        const d = x.getImageData(0, 0, w, h).data; let n = 0, sum = 0;
        for (let i = 0; i < d.length; i += 4) if (d[i + 3] > 128) { n++; sum += (0.2126 * d[i] + 0.7152 * d[i + 1] + 0.0722 * d[i + 2]) / 255; }
        res(n > 20 ? (n > d.length / 4 * 0.97 ? 0.5 : sum / n) : -1); // image pleine : elle a déjà son fond
      } catch (e) { res(-1); } };
      // adresse légèrement différente : sinon l'iPhone réutilise l'image déjà affichée (sans autorisation de lecture) et la mesure échoue
      im.onerror = () => res(-1); im.src = url + (url.includes("?") ? "&" : "?") + "tvo-lum=1";
    });
    cache.set(url, p); return p;
  };
  const fix = (img) => { const u = img.currentSrc || img.src; if (!u || img.dataset.lw === u) return; img.dataset.lw = u;
    isDark(u).then((dk) => { if (img.dataset.lw === u) img.classList.toggle("logo-white", dk); }); };
  // Plaque des studios : claire par défaut, sombre quand le logo est presque blanc
  const plq = (img) => { const u = img.currentSrc || img.src; if (!u || img.dataset.lw === u) return; img.dataset.lw = u; lum(u).then((v) => img.parentElement && img.parentElement.classList.toggle("dk", v > 0.86)); };
  const scan = (root) => { if (!root.querySelectorAll) return; root.querySelectorAll(SEL).forEach(fix); root.querySelectorAll(".plq img").forEach(plq); };
  new MutationObserver((ms) => ms.forEach((m) => m.addedNodes.forEach((n) => { if (n.nodeType !== 1) return; if (n.matches && n.matches(SEL)) fix(n); scan(n); }))).observe(document.documentElement, { childList: true, subtree: true });
  scan(document);
})();
